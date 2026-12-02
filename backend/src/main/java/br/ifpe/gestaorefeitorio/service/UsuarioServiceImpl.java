package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.PaginaDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioEdicaoDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioResponseDTO;
import br.ifpe.gestaorefeitorio.exception.AnonimizacaoNaoPermitidaException;
import br.ifpe.gestaorefeitorio.exception.AutoDesativacaoNaoPermitidaException;
import br.ifpe.gestaorefeitorio.exception.AutoRebaixamentoNaoPermitidoException;
import br.ifpe.gestaorefeitorio.exception.ConfirmacaoObrigatoriaException;
import br.ifpe.gestaorefeitorio.exception.ConviteNaoPermitidoException;
import br.ifpe.gestaorefeitorio.exception.EmailJaCadastradoException;
import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.exception.SenhaLocalNaoPermitidaException;
import br.ifpe.gestaorefeitorio.exception.UsuarioAnonimizadoException;
import br.ifpe.gestaorefeitorio.exception.UsuarioNaoEncontradoPorIdException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioServiceImpl implements UsuarioService {

    static final String NOME_ANONIMIZADO = "Usuário anonimizado";

    private final UsuarioRepository usuarioRepository;
    private final ConviteService conviteService;
    private final PasswordEncoder passwordEncoder;
    private final TentativasLoginService tentativasLoginService;
    private final GeradorSenha geradorSenha;
    private final AuditoriaService auditoriaService;
    private final AvisoContaService avisoContaService;

    @Override
    @Transactional
    public void redefinirSenha(UUID id, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);
        exigirNaoAnonimizada(usuario);
        exigirContaLocal(usuario, adminAutenticado);
        String senhaNova = gerarNovaSenha(usuario);
        usuario.encerrarTodasAsSessoes();
        usuarioRepository.save(usuario);

        // Se o e-mail falhar, a EnvioEmailException desfaz a transação: a conta fica com a senha anterior,
        // e não com uma que ninguém recebeu.
        conviteService.enviarSenhaRedefinida(usuario, senhaNova);
        // Senha nova libera o login na hora, mesmo que o e-mail estivesse bloqueado por tentativas erradas.
        tentativasLoginService.limpar(chaveDeLogin(usuario));
        auditoriaService.registrar(AcaoAuditoria.SENHA_REDEFINIDA, usuario.getId(), null);
        log.info("Senha local redefinida e enviada por e-mail para {} (por {})",
                LogSeguro.email(usuario.getEmail()), LogSeguro.email(adminAutenticado.getEmail()));
    }

    @Override
    @Transactional
    public void removerSenha(UUID id, Usuario adminAutenticado, boolean confirmado) {
        exigirConfirmacao(confirmado);
        Usuario usuario = buscarEntidade(id);
        exigirContaLocal(usuario, adminAutenticado);
        boolean tinhaSenha = usuario.getSenhaHash() != null;
        usuario.setSenhaHash(null);
        usuario.encerrarTodasAsSessoes();
        usuarioRepository.save(usuario);
        tentativasLoginService.limpar(chaveDeLogin(usuario));
        auditoriaService.registrar(AcaoAuditoria.SENHA_REMOVIDA, usuario.getId(), null);
        log.info("Senha local removida de {} (por {})", LogSeguro.email(usuario.getEmail()), LogSeguro.email(adminAutenticado.getEmail()));
        if (tinhaSenha) {
            avisoContaService.avisarSenhaRemovida(usuario);
        }
    }

    // Desativar e remover senha tiram o acesso de alguém (#467): o cliente precisa confirmar de forma explícita.
    private static void exigirConfirmacao(boolean confirmado) {
        if (!confirmado) {
            throw new ConfirmacaoObrigatoriaException();
        }
    }

    // Conta do Google não ganha senha local paralela (#464): o acesso dela é controlado pelo Google.
    private static void exigirContaLocal(Usuario usuario, Usuario adminAutenticado) {
        if (!usuario.isContaLocal()) {
            log.info("Operação de senha negada: {} entra pelo Google (por {})",
                    LogSeguro.email(usuario.getEmail()), LogSeguro.email(adminAutenticado.getEmail()));
            throw new SenhaLocalNaoPermitidaException();
        }
    }

    // Mesma normalização do login local, que é a chave do bloqueio de tentativas.
    private static String chaveDeLogin(Usuario usuario) {
        return EmailNormalizado.de(usuario.getEmail());
    }

    @Override
    @Transactional
    public UsuarioResponseDTO cadastrar(UsuarioRequestDTO request) {
        // Sem normalizar, "Fulano@IFPE.edu.br" viraria uma segunda conta e não entraria pelo login local,
        // que procura sempre em minúsculas.
        String email = EmailNormalizado.de(request.email());
        if (usuarioRepository.existsByEmail(email)) {
            log.info("Cadastro negado: e-mail {} já cadastrado", LogSeguro.email(email));
            throw new EmailJaCadastradoException();
        }

        Usuario usuario = new Usuario();
        usuario.setNome(request.nome());
        usuario.setEmail(email);
        usuario.setPerfil(request.perfil());
        usuario.setProvedorAutenticacao(request.provedorAutenticacao() == null
                ? ProvedorAutenticacao.GOOGLE
                : request.provedorAutenticacao());
        usuario.setAtivo(true);
        // Conta local nasce com senha gerada pelo sistema (#462), que só vai para o e-mail do usuário.
        String senhaInicial = usuario.isContaLocal() ? gerarNovaSenha(usuario) : null;
        usuario = usuarioRepository.save(usuario);
        auditoriaService.registrar(AcaoAuditoria.USUARIO_CADASTRADO, usuario.getId(),
                "perfil " + usuario.getPerfil() + ", provedor " + usuario.getProvedorAutenticacao());

        log.info("Usuário cadastrado: {} (perfil {}, provedor {})",
                LogSeguro.email(usuario.getEmail()), usuario.getPerfil(), usuario.getProvedorAutenticacao());
        return paraDTO(usuario, tentarEnviarConvite(usuario, senhaInicial));
    }

    // Falha de e-mail não desfaz o cadastro (#208): o ADMIN vê conviteEnviado=false e pode reenviar.
    // Na conta local, o reenvio gera outra senha, porque a desta tentativa não fica guardada em lugar nenhum.
    private boolean tentarEnviarConvite(Usuario usuario, String senhaInicial) {
        try {
            enviarConvite(usuario, senhaInicial);
            log.info("Convite enviado para {}", LogSeguro.email(usuario.getEmail()));
            return true;
        } catch (EnvioEmailException e) {
            log.error("Convite não enviado para {}; o usuário continua cadastrado", LogSeguro.email(usuario.getEmail()));
            return false;
        }
    }

    private void enviarConvite(Usuario usuario, String senhaInicial) {
        if (usuario.isContaLocal()) {
            conviteService.enviarConviteContaLocal(usuario, senhaInicial);
        } else {
            conviteService.enviarConvite(usuario);
        }
    }

    // Guarda só o hash: a senha em texto existe apenas até o e-mail ser montado, e nunca vai para log.
    private String gerarNovaSenha(Usuario usuario) {
        String senha = geradorSenha.gerar();
        usuario.setSenhaHash(passwordEncoder.encode(senha));
        return senha;
    }

    @Override
    @Transactional
    public void reenviarConvite(UUID id) {
        Usuario usuario = buscarEntidade(id);
        exigirNaoAnonimizada(usuario);

        if (!usuario.isAtivo()) {
            throw new ConviteNaoPermitidoException("Não é possível reenviar convite para usuário inativo");
        }
        if (usuario.getPrimeiroAcessoEm() != null) {
            throw new ConviteNaoPermitidoException("Usuário já acessou o sistema; não é preciso reenviar o convite");
        }

        String senhaNova = null;
        if (usuario.isContaLocal()) {
            senhaNova = gerarNovaSenha(usuario);
            usuarioRepository.save(usuario);
            tentativasLoginService.limpar(chaveDeLogin(usuario));
        }

        // Aqui a EnvioEmailException sobe (503): o reenvio foi pedido explicitamente pelo ADMIN. Com a transação
        // desfeita, a conta local continua com a senha anterior, e não com uma que ninguém recebeu.
        enviarConvite(usuario, senhaNova);
        auditoriaService.registrar(AcaoAuditoria.CONVITE_REENVIADO, usuario.getId(), null);
        log.info("Convite reenviado para {}", LogSeguro.email(usuario.getEmail()));
    }

    @Override
    public List<UsuarioResponseDTO> listarTodos() {
        return usuarioRepository.findAll().stream()
                .map(this::paraDTO)
                .toList();
    }

    @Override
    public PaginaDTO<UsuarioResponseDTO> listar(Pageable paginacao) {
        return PaginaDTO.de(usuarioRepository.findAll(paginacao).map(this::paraDTO));
    }

    @Override
    public UsuarioResponseDTO buscarPorId(UUID id) {
        return paraDTO(buscarEntidade(id));
    }

    @Override
    @Transactional
    public UsuarioResponseDTO editar(UUID id, UsuarioEdicaoDTO request, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);
        // Editar o nome devolveria um dado pessoal a uma conta anonimizada.
        exigirNaoAnonimizada(usuario);

        // Mesmo motivo da autodesativação: o ADMIN que se rebaixa perde o acesso e o sistema pode ficar sem ADMIN.
        if (usuario.getId().equals(adminAutenticado.getId()) && request.perfil() != Perfil.ADMIN) {
            log.info("Auto-rebaixamento bloqueado para {} (perfil pedido: {})",
                    LogSeguro.email(adminAutenticado.getEmail()), request.perfil());
            throw new AutoRebaixamentoNaoPermitidoException();
        }

        String alteracoes = descreverAlteracoes(usuario, request);
        Perfil perfilAnterior = usuario.getPerfil();
        // Com outro perfil, a sessão aberta com o perfil anterior não deve continuar valendo (#460).
        if (perfilAnterior != request.perfil()) {
            usuario.encerrarTodasAsSessoes();
        }
        usuario.setNome(request.nome());
        usuario.setPerfil(request.perfil());
        usuario = usuarioRepository.save(usuario);
        auditoriaService.registrar(AcaoAuditoria.USUARIO_EDITADO, usuario.getId(), alteracoes);

        log.info("Usuário editado: {} (perfil {}, por {})",
                LogSeguro.email(usuario.getEmail()), usuario.getPerfil(), LogSeguro.email(adminAutenticado.getEmail()));
        if (perfilAnterior != usuario.getPerfil()) {
            avisoContaService.avisarPerfilAlterado(usuario, perfilAnterior);
        }
        return paraDTO(usuario);
    }

    @Override
    @Transactional
    public UsuarioResponseDTO desativar(UUID id, Usuario adminAutenticado, boolean confirmado) {
        exigirConfirmacao(confirmado);
        Usuario usuario = buscarEntidade(id);

        if (usuario.getId().equals(adminAutenticado.getId())) {
            log.info("Autodesativação bloqueada para {}", LogSeguro.email(adminAutenticado.getEmail()));
            throw new AutoDesativacaoNaoPermitidaException();
        }

        boolean estavaAtivo = usuario.isAtivo();
        usuario.setAtivo(false);
        // Sem isso, reativar a conta faria os tokens antigos voltarem a valer (#460).
        usuario.encerrarTodasAsSessoes();
        usuario = usuarioRepository.save(usuario);
        auditoriaService.registrar(AcaoAuditoria.USUARIO_DESATIVADO, usuario.getId(), null);

        log.info("Usuário desativado: {} (por {})", LogSeguro.email(usuario.getEmail()), LogSeguro.email(adminAutenticado.getEmail()));
        if (estavaAtivo) {
            avisoContaService.avisarContaDesativada(usuario);
        }
        return paraDTO(usuario);
    }

    @Override
    @Transactional
    public UsuarioResponseDTO reativar(UUID id, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);
        exigirNaoAnonimizada(usuario);
        if (usuario.isAtivo()) {
            log.debug("Reativação sem efeito: {} já está ativo", LogSeguro.email(usuario.getEmail()));
            return paraDTO(usuario);
        }

        usuario.setAtivo(true);
        usuario = usuarioRepository.save(usuario);
        auditoriaService.registrar(AcaoAuditoria.USUARIO_REATIVADO, usuario.getId(), null);

        log.info("Usuário reativado: {} (por {})", LogSeguro.email(usuario.getEmail()), LogSeguro.email(adminAutenticado.getEmail()));
        return paraDTO(usuario);
    }

    @Override
    @Transactional
    public UsuarioResponseDTO anonimizar(UUID id, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);
        if (usuario.isAnonimizado()) {
            throw new AnonimizacaoNaoPermitidaException("A conta já foi anonimizada");
        }
        // Só conta já desativada: anonimizar é o passo final, depois de a pessoa ter perdido o acesso.
        if (usuario.isAtivo()) {
            throw new AnonimizacaoNaoPermitidaException("Desative a conta antes de anonimizá-la");
        }

        usuario.setNome(NOME_ANONIMIZADO);
        // O e-mail é único na tabela: o ID mantém a unicidade, e o domínio .invalid nunca recebe e-mail
        // (RFC 2606). Assim o e-mail original fica livre para um novo cadastro.
        usuario.setEmail("anonimizado-" + usuario.getId() + "@anonimizado.invalid");
        usuario.setSenhaHash(null);
        usuario.encerrarTodasAsSessoes();
        usuario.setAnonimizadoEm(Instant.now());
        usuario = usuarioRepository.save(usuario);
        auditoriaService.registrar(AcaoAuditoria.USUARIO_ANONIMIZADO, usuario.getId(), null);

        // Só o ID: o e-mail original não deve reaparecer nem no log.
        log.info("Usuário anonimizado: {} (por {})", usuario.getId(), LogSeguro.email(adminAutenticado.getEmail()));
        return paraDTO(usuario);
    }

    private static void exigirNaoAnonimizada(Usuario usuario) {
        if (usuario.isAnonimizado()) {
            throw new UsuarioAnonimizadoException();
        }
    }

    // Só diz o que mudou: o nome antigo e o novo ficariam na trilha para sempre, mesmo depois da anonimização.
    private static String descreverAlteracoes(Usuario usuario, UsuarioEdicaoDTO request) {
        List<String> alteracoes = new ArrayList<>();
        if (usuario.getPerfil() != request.perfil()) {
            alteracoes.add("perfil " + usuario.getPerfil() + " para " + request.perfil());
        }
        if (!usuario.getNome().equals(request.nome())) {
            alteracoes.add("nome alterado");
        }
        return alteracoes.isEmpty() ? "sem alterações" : String.join(", ", alteracoes);
    }

    private Usuario buscarEntidade(UUID id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new UsuarioNaoEncontradoPorIdException(id));
    }

    private UsuarioResponseDTO paraDTO(Usuario usuario) {
        return paraDTO(usuario, null);
    }

    private UsuarioResponseDTO paraDTO(Usuario usuario, Boolean conviteEnviado) {
        return new UsuarioResponseDTO(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getPerfil(),
                usuario.isAtivo(),
                usuario.getCriadoEm(),
                usuario.getPrimeiroAcessoEm(),
                usuario.getSenhaHash() != null,
                usuario.getProvedorAutenticacao(),
                usuario.getAnonimizadoEm(),
                conviteEnviado);
    }
}
