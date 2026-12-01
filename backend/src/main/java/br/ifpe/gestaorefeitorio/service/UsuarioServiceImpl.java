package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.PaginaDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioEdicaoDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioResponseDTO;
import br.ifpe.gestaorefeitorio.exception.AutoDesativacaoNaoPermitidaException;
import br.ifpe.gestaorefeitorio.exception.AutoRebaixamentoNaoPermitidoException;
import br.ifpe.gestaorefeitorio.exception.ConviteNaoPermitidoException;
import br.ifpe.gestaorefeitorio.exception.EmailJaCadastradoException;
import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.exception.SenhaLocalNaoPermitidaException;
import br.ifpe.gestaorefeitorio.exception.UsuarioNaoEncontradoPorIdException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final ConviteService conviteService;
    private final PasswordEncoder passwordEncoder;
    private final TentativasLoginService tentativasLoginService;
    private final GeradorSenha geradorSenha;

    @Override
    @Transactional
    public void redefinirSenha(UUID id, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);
        exigirContaLocal(usuario, adminAutenticado);
        String senhaNova = gerarNovaSenha(usuario);
        usuario.encerrarTodasAsSessoes();
        usuarioRepository.save(usuario);

        // Se o e-mail falhar, a EnvioEmailException desfaz a transação: a conta fica com a senha anterior,
        // e não com uma que ninguém recebeu.
        conviteService.enviarSenhaRedefinida(usuario, senhaNova);
        // Senha nova libera o login na hora, mesmo que o e-mail estivesse bloqueado por tentativas erradas.
        tentativasLoginService.limpar(chaveDeLogin(usuario));
        log.info("Senha local redefinida e enviada por e-mail para {} (por {})",
                usuario.getEmail(), adminAutenticado.getEmail());
    }

    @Override
    public void removerSenha(UUID id, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);
        exigirContaLocal(usuario, adminAutenticado);
        usuario.setSenhaHash(null);
        usuario.encerrarTodasAsSessoes();
        usuarioRepository.save(usuario);
        tentativasLoginService.limpar(chaveDeLogin(usuario));
        log.info("Senha local removida de {} (por {})", usuario.getEmail(), adminAutenticado.getEmail());
    }

    // Conta do Google não ganha senha local paralela (#464): o acesso dela é controlado pelo Google.
    private static void exigirContaLocal(Usuario usuario, Usuario adminAutenticado) {
        if (!usuario.isContaLocal()) {
            log.info("Operação de senha negada: {} entra pelo Google (por {})",
                    usuario.getEmail(), adminAutenticado.getEmail());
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
            log.info("Cadastro negado: e-mail {} já cadastrado", email);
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

        log.info("Usuário cadastrado: {} (perfil {}, provedor {})",
                usuario.getEmail(), usuario.getPerfil(), usuario.getProvedorAutenticacao());
        return paraDTO(usuario, tentarEnviarConvite(usuario, senhaInicial));
    }

    // Falha de e-mail não desfaz o cadastro (#208): o ADMIN vê conviteEnviado=false e pode reenviar.
    // Na conta local, o reenvio gera outra senha, porque a desta tentativa não fica guardada em lugar nenhum.
    private boolean tentarEnviarConvite(Usuario usuario, String senhaInicial) {
        try {
            enviarConvite(usuario, senhaInicial);
            log.info("Convite enviado para {}", usuario.getEmail());
            return true;
        } catch (EnvioEmailException e) {
            log.error("Convite não enviado para {}; o usuário continua cadastrado", usuario.getEmail());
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
        log.info("Convite reenviado para {}", usuario.getEmail());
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
    public UsuarioResponseDTO editar(UUID id, UsuarioEdicaoDTO request, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);

        // Mesmo motivo da autodesativação: o ADMIN que se rebaixa perde o acesso e o sistema pode ficar sem ADMIN.
        if (usuario.getId().equals(adminAutenticado.getId()) && request.perfil() != Perfil.ADMIN) {
            log.info("Auto-rebaixamento bloqueado para {} (perfil pedido: {})",
                    adminAutenticado.getEmail(), request.perfil());
            throw new AutoRebaixamentoNaoPermitidoException();
        }

        // Com outro perfil, a sessão aberta com o perfil anterior não deve continuar valendo (#460).
        if (usuario.getPerfil() != request.perfil()) {
            usuario.encerrarTodasAsSessoes();
        }
        usuario.setNome(request.nome());
        usuario.setPerfil(request.perfil());
        usuario = usuarioRepository.save(usuario);

        log.info("Usuário editado: {} (perfil {}, por {})",
                usuario.getEmail(), usuario.getPerfil(), adminAutenticado.getEmail());
        return paraDTO(usuario);
    }

    @Override
    public UsuarioResponseDTO desativar(UUID id, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);

        if (usuario.getId().equals(adminAutenticado.getId())) {
            log.info("Autodesativação bloqueada para {}", adminAutenticado.getEmail());
            throw new AutoDesativacaoNaoPermitidaException();
        }

        usuario.setAtivo(false);
        // Sem isso, reativar a conta faria os tokens antigos voltarem a valer (#460).
        usuario.encerrarTodasAsSessoes();
        usuario = usuarioRepository.save(usuario);

        log.info("Usuário desativado: {} (por {})", usuario.getEmail(), adminAutenticado.getEmail());
        return paraDTO(usuario);
    }

    @Override
    public UsuarioResponseDTO reativar(UUID id, Usuario adminAutenticado) {
        Usuario usuario = buscarEntidade(id);
        if (usuario.isAtivo()) {
            log.debug("Reativação sem efeito: {} já está ativo", usuario.getEmail());
            return paraDTO(usuario);
        }

        usuario.setAtivo(true);
        usuario = usuarioRepository.save(usuario);

        log.info("Usuário reativado: {} (por {})", usuario.getEmail(), adminAutenticado.getEmail());
        return paraDTO(usuario);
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
                conviteEnviado);
    }
}
