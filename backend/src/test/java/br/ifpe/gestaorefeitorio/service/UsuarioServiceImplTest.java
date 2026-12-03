package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.UsuarioEdicaoDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioResponseDTO;
import br.ifpe.gestaorefeitorio.exception.AnonimizacaoNaoPermitidaException;
import br.ifpe.gestaorefeitorio.exception.AutoDesativacaoNaoPermitidaException;
import br.ifpe.gestaorefeitorio.exception.ConfirmacaoObrigatoriaException;
import br.ifpe.gestaorefeitorio.exception.ConviteNaoPermitidoException;
import br.ifpe.gestaorefeitorio.exception.AutoRebaixamentoNaoPermitidoException;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Cobre os critérios de aceite da US03/#71 na camada de regra de negócio,
 * mockando a persistência.
 */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ConviteService conviteService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TentativasLoginService tentativasLoginService;

    @Mock
    private GeradorSenha geradorSenha;

    @Mock
    private AuditoriaService auditoriaService;

    @Mock
    private AvisoContaService avisoContaService;

    @InjectMocks
    private UsuarioServiceImpl usuarioService;

    private final Usuario admin = usuarioComId(UUID.randomUUID(), "admin@ifpe.edu.br", Perfil.ADMIN, true);

    private Usuario usuarioComId(UUID id, String email, Perfil perfil, boolean ativo) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(email);
        usuario.setPerfil(perfil);
        usuario.setAtivo(ativo);
        return usuario;
    }

    @Test
    void deveCadastrarUsuarioComAtivoVerdadeiro() {
        UsuarioRequestDTO request = new UsuarioRequestDTO("Ana Cozinha", "ana@ifpe.edu.br", Perfil.COZINHA);
        when(usuarioRepository.existsByEmail("ana@ifpe.edu.br")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> {
            Usuario salvo = chamada.getArgument(0);
            salvo.setId(UUID.randomUUID());
            return salvo;
        });

        UsuarioResponseDTO resposta = usuarioService.cadastrar(request);

        assertThat(resposta.nome()).isEqualTo("Ana Cozinha");
        assertThat(resposta.email()).isEqualTo("ana@ifpe.edu.br");
        assertThat(resposta.perfil()).isEqualTo(Perfil.COZINHA);
        assertThat(resposta.ativo()).isTrue();

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertThat(captor.getValue().isAtivo()).isTrue();
    }

    @Test
    void deveNormalizarEmailAntesDeVerificarDuplicidadeESalvar() {
        UsuarioRequestDTO request = new UsuarioRequestDTO("Ana", "Ana.Cozinha@IFPE.edu.br", Perfil.COZINHA);
        when(usuarioRepository.existsByEmail("ana.cozinha@ifpe.edu.br")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO resposta = usuarioService.cadastrar(request);

        assertThat(resposta.email()).isEqualTo("ana.cozinha@ifpe.edu.br");
        verify(usuarioRepository).existsByEmail("ana.cozinha@ifpe.edu.br");
    }

    @Test
    void deveLancarEmailJaCadastradoQuandoEmailDuplicado() {
        UsuarioRequestDTO request = new UsuarioRequestDTO("Outro", "duplicado@ifpe.edu.br", Perfil.NUTRICIONISTA);
        when(usuarioRepository.existsByEmail("duplicado@ifpe.edu.br")).thenReturn(true);

        assertThrows(EmailJaCadastradoException.class, () -> usuarioService.cadastrar(request));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveListarTodosMapeandoParaDTO() {
        Usuario u1 = usuarioComId(UUID.randomUUID(), "a@ifpe.edu.br", Perfil.ADMIN, true);
        Usuario u2 = usuarioComId(UUID.randomUUID(), "b@ifpe.edu.br", Perfil.COZINHA, false);
        when(usuarioRepository.findAll()).thenReturn(List.of(u1, u2));

        List<UsuarioResponseDTO> resposta = usuarioService.listarTodos();

        assertThat(resposta).hasSize(2);
        assertThat(resposta.get(0).email()).isEqualTo("a@ifpe.edu.br");
        assertThat(resposta.get(1).ativo()).isFalse();
    }

    @Test
    void deveBuscarPorIdQuandoExiste() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "nutri@ifpe.edu.br", Perfil.NUTRICIONISTA, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));

        UsuarioResponseDTO resposta = usuarioService.buscarPorId(id);

        assertThat(resposta.id()).isEqualTo(id);
        assertThat(resposta.email()).isEqualTo("nutri@ifpe.edu.br");
    }

    @Test
    void deveLancarNaoEncontradoQuandoBuscarPorIdInexistente() {
        UUID id = UUID.randomUUID();
        when(usuarioRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoPorIdException.class, () -> usuarioService.buscarPorId(id));
    }

    @Test
    void deveEditarNomeEPerfil() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioEdicaoDTO request = new UsuarioEdicaoDTO("Novo Nome", Perfil.NUTRICIONISTA);
        UsuarioResponseDTO resposta = usuarioService.editar(id, request, admin);

        assertThat(resposta.nome()).isEqualTo("Novo Nome");
        assertThat(resposta.perfil()).isEqualTo(Perfil.NUTRICIONISTA);
    }

    @Test
    void deveLancarNaoEncontradoQuandoEditarIdInexistente() {
        UUID id = UUID.randomUUID();
        when(usuarioRepository.findById(id)).thenReturn(Optional.empty());

        UsuarioEdicaoDTO request = new UsuarioEdicaoDTO("Nome", Perfil.ADMIN);

        assertThrows(UsuarioNaoEncontradoPorIdException.class, () -> usuarioService.editar(id, request, admin));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveDesativarUsuarioExistente() {
        UUID idAlvo = UUID.randomUUID();
        UUID idAdmin = UUID.randomUUID();
        Usuario alvo = usuarioComId(idAlvo, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        Usuario admin = usuarioComId(idAdmin, "admin@ifpe.edu.br", Perfil.ADMIN, true);

        when(usuarioRepository.findById(idAlvo)).thenReturn(Optional.of(alvo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO resposta = usuarioService.desativar(idAlvo, admin, true);

        assertThat(resposta.ativo()).isFalse();
        verify(auditoriaService).registrar(AcaoAuditoria.USUARIO_DESATIVADO, idAlvo, null);
        verify(avisoContaService).avisarContaDesativada(alvo);
    }

    @Test
    void desativarOuRemoverSenhaSemConfirmacaoDeveSerRecusadoSemMexerEmNada() {
        UUID id = UUID.randomUUID();

        assertThrows(ConfirmacaoObrigatoriaException.class, () -> usuarioService.desativar(id, admin, false));
        assertThrows(ConfirmacaoObrigatoriaException.class, () -> usuarioService.removerSenha(id, admin, false));

        verifyNoInteractions(usuarioRepository, auditoriaService, avisoContaService, tentativasLoginService);
    }

    @Test
    void desativarContaJaInativaNaoDeveAvisarDeNovo() {
        UUID idAlvo = UUID.randomUUID();
        Usuario inativo = usuarioComId(idAlvo, "cozinha@ifpe.edu.br", Perfil.COZINHA, false);
        when(usuarioRepository.findById(idAlvo)).thenReturn(Optional.of(inativo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        usuarioService.desativar(idAlvo, admin, true);

        verifyNoInteractions(avisoContaService);
    }

    @Test
    void edicaoDeveRegistrarSoOQueMudouSemONome() {
        UUID idAlvo = UUID.randomUUID();
        Usuario alvo = usuarioComId(idAlvo, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        when(usuarioRepository.findById(idAlvo)).thenReturn(Optional.of(alvo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        usuarioService.editar(idAlvo, new UsuarioEdicaoDTO(alvo.getNome(), Perfil.NUTRICIONISTA), admin);

        verify(auditoriaService).registrar(AcaoAuditoria.USUARIO_EDITADO, idAlvo, "perfil COZINHA para NUTRICIONISTA");
        verify(avisoContaService).avisarPerfilAlterado(alvo, Perfil.COZINHA);
    }

    @Test
    void edicaoSemTrocaDePerfilNaoDeveAvisar() {
        UUID idAlvo = UUID.randomUUID();
        Usuario alvo = usuarioComId(idAlvo, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        when(usuarioRepository.findById(idAlvo)).thenReturn(Optional.of(alvo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        usuarioService.editar(idAlvo, new UsuarioEdicaoDTO("Nome novo", Perfil.COZINHA), admin);

        verifyNoInteractions(avisoContaService);
    }

    @Test
    void anonimizarContaAtivaOuJaAnonimizadaDeveSerRecusado() {
        UUID idAtivo = UUID.randomUUID();
        when(usuarioRepository.findById(idAtivo))
                .thenReturn(Optional.of(usuarioComId(idAtivo, "ativo@ifpe.edu.br", Perfil.COZINHA, true)));
        UUID idAnonimizado = UUID.randomUUID();
        Usuario anonimizado = usuarioComId(idAnonimizado, "x@anonimizado.invalid", Perfil.COZINHA, false);
        anonimizado.setAnonimizadoEm(Instant.now());
        when(usuarioRepository.findById(idAnonimizado)).thenReturn(Optional.of(anonimizado));

        assertThrows(AnonimizacaoNaoPermitidaException.class, () -> usuarioService.anonimizar(idAtivo, admin));
        assertThrows(AnonimizacaoNaoPermitidaException.class, () -> usuarioService.anonimizar(idAnonimizado, admin));
        assertThrows(UsuarioAnonimizadoException.class, () -> usuarioService.reativar(idAnonimizado, admin));
        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(auditoriaService);
    }

    @Test
    void anonimizarDeveTrocarNomeEEmailApagarSenhaEEncerrarSessoes() {
        UUID id = UUID.randomUUID();
        Usuario inativo = usuarioComId(id, "pessoa@ifpe.edu.br", Perfil.COZINHA, false);
        inativo.setSenhaHash("hash");
        int versaoAntes = inativo.getVersaoSessao();
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(inativo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO resposta = usuarioService.anonimizar(id, admin);

        assertThat(resposta.nome()).isEqualTo("Usuário anonimizado");
        assertThat(resposta.email()).isEqualTo("anonimizado-" + id + "@anonimizado.invalid");
        assertThat(resposta.anonimizadoEm()).isNotNull();
        assertThat(inativo.getSenhaHash()).isNull();
        assertThat(inativo.getVersaoSessao()).isGreaterThan(versaoAntes);
        verify(auditoriaService).registrar(AcaoAuditoria.USUARIO_ANONIMIZADO, id, null);
    }

    @Test
    void deveLancarNaoEncontradoQuandoDesativarIdInexistente() {
        UUID idAlvo = UUID.randomUUID();
        Usuario admin = usuarioComId(UUID.randomUUID(), "admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(idAlvo)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoPorIdException.class, () -> usuarioService.desativar(idAlvo, admin, true));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveBloquearAutodesativacaoDoProprioAdmin() {
        UUID id = UUID.randomUUID();
        Usuario admin = usuarioComId(id, "admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(admin));

        assertThrows(AutoDesativacaoNaoPermitidaException.class, () -> usuarioService.desativar(id, admin, true));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveBloquearAutoRebaixamentoDoProprioAdminParaQualquerOutroPerfil() {
        when(usuarioRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

        for (Perfil perfil : List.of(Perfil.NUTRICIONISTA, Perfil.COZINHA)) {
            UsuarioEdicaoDTO request = new UsuarioEdicaoDTO("Admin", perfil);
            assertThrows(AutoRebaixamentoNaoPermitidoException.class,
                    () -> usuarioService.editar(admin.getId(), request, admin));
        }

        assertThat(admin.getPerfil()).isEqualTo(Perfil.ADMIN);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void devePermitirAoAdminEditarOProprioNomeMantendoPerfilAdmin() {
        when(usuarioRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO resposta = usuarioService.editar(admin.getId(),
                new UsuarioEdicaoDTO("Nome Novo do Admin", Perfil.ADMIN), admin);

        assertThat(resposta.nome()).isEqualTo("Nome Novo do Admin");
        assertThat(resposta.perfil()).isEqualTo(Perfil.ADMIN);
    }

    @Test
    void devePermitirAoAdminRebaixarOutroAdmin() {
        UUID idOutro = UUID.randomUUID();
        Usuario outroAdmin = usuarioComId(idOutro, "outro.admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(idOutro)).thenReturn(Optional.of(outroAdmin));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO resposta = usuarioService.editar(idOutro,
                new UsuarioEdicaoDTO("Outro Admin", Perfil.NUTRICIONISTA), admin);

        assertThat(resposta.perfil()).isEqualTo(Perfil.NUTRICIONISTA);
    }

    @Test
    void deveReativarUsuarioDesativado() {
        UUID id = UUID.randomUUID();
        Usuario alvo = usuarioComId(id, "cozinha@ifpe.edu.br", Perfil.COZINHA, false);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(alvo));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO resposta = usuarioService.reativar(id, admin);

        assertThat(resposta.ativo()).isTrue();
        verify(usuarioRepository).save(alvo);
    }

    @Test
    void reativarUsuarioJaAtivoNaoDeveGravarNada() {
        UUID id = UUID.randomUUID();
        Usuario alvo = usuarioComId(id, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(alvo));

        UsuarioResponseDTO resposta = usuarioService.reativar(id, admin);

        assertThat(resposta.ativo()).isTrue();
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveLancarNaoEncontradoQuandoReativarIdInexistente() {
        UUID id = UUID.randomUUID();
        when(usuarioRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoPorIdException.class, () -> usuarioService.reativar(id, admin));
    }

    // Redefinição gerada pelo sistema e enviada por e-mail (#463).
    @Test
    void deveRedefinirSenhaGerandoHashNovoEnviandoPorEmailELiberandoOBloqueio() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "Nutri@IFPE.edu.br", Perfil.NUTRICIONISTA, true);
        usuario.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        usuario.setSenhaHash("hash-antigo");
        Usuario admin = usuarioComId(UUID.randomUUID(), "admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));
        when(geradorSenha.gerar()).thenReturn("SenhaNova2345678");
        when(passwordEncoder.encode("SenhaNova2345678")).thenReturn("hash-bcrypt");

        usuarioService.redefinirSenha(id, admin);

        assertThat(usuario.getSenhaHash()).isEqualTo("hash-bcrypt");
        var ordem = inOrder(usuarioRepository, conviteService, tentativasLoginService);
        ordem.verify(usuarioRepository).save(usuario);
        ordem.verify(conviteService).enviarSenhaRedefinida(usuario, "SenhaNova2345678");
        ordem.verify(tentativasLoginService).limpar("nutri@ifpe.edu.br");
    }

    @Test
    void redefinicaoDeveDeixarAFalhaDeEmailSubirSemLiberarOBloqueio() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "nutri@ifpe.edu.br", Perfil.NUTRICIONISTA, true);
        usuario.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        Usuario admin = usuarioComId(UUID.randomUUID(), "admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));
        when(geradorSenha.gerar()).thenReturn("SenhaNova2345678");
        doThrow(new EnvioEmailException(new RuntimeException("smtp fora")))
                .when(conviteService).enviarSenhaRedefinida(any(), any());

        assertThrows(EnvioEmailException.class, () -> usuarioService.redefinirSenha(id, admin));

        verifyNoInteractions(tentativasLoginService);
    }

    @Test
    void deveRemoverSenhaELiberarBloqueioDeTentativas() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        usuario.setSenhaHash("hash-antigo");
        usuario.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        Usuario admin = usuarioComId(UUID.randomUUID(), "admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));

        usuarioService.removerSenha(id, admin, true);

        assertThat(usuario.getSenhaHash()).isNull();
        verify(usuarioRepository).save(usuario);
        verify(tentativasLoginService).limpar("cozinha@ifpe.edu.br");
        verify(avisoContaService).avisarSenhaRemovida(usuario);
    }

    @Test
    void removerSenhaDeContaQueJaNaoTinhaSenhaNaoDeveAvisar() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        usuario.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));

        usuarioService.removerSenha(id, admin, true);

        verifyNoInteractions(avisoContaService);
    }

    @Test
    void deveLancarExcecaoAoDefinirOuRemoverSenhaDeUsuarioInexistente() {
        UUID id = UUID.randomUUID();
        Usuario admin = usuarioComId(UUID.randomUUID(), "admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoPorIdException.class,
                () -> usuarioService.redefinirSenha(id, admin));
        assertThrows(UsuarioNaoEncontradoPorIdException.class, () -> usuarioService.removerSenha(id, admin, true));

        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, tentativasLoginService, geradorSenha, conviteService);
    }

    @Test
    void deveRecusarDefinirOuRemoverSenhaDeContaDoGoogleSemGravarNada() {
        UUID id = UUID.randomUUID();
        Usuario contaGoogle = usuarioComId(id, "google@ifpe.edu.br", Perfil.COZINHA, true);
        Usuario admin = usuarioComId(UUID.randomUUID(), "admin@ifpe.edu.br", Perfil.ADMIN, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(contaGoogle));

        assertThrows(SenhaLocalNaoPermitidaException.class,
                () -> usuarioService.redefinirSenha(id, admin));
        assertThrows(SenhaLocalNaoPermitidaException.class, () -> usuarioService.removerSenha(id, admin, true));

        assertThat(contaGoogle.getSenhaHash()).isNull();
        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, tentativasLoginService, geradorSenha, conviteService);
    }

    @Test
    void cadastroDeveUsarGooglePorPadraoELocalQuandoInformado() {
        when(usuarioRepository.existsByEmail(any())).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO semCampo = usuarioService.cadastrar(
                new UsuarioRequestDTO("Ana", "ana@ifpe.edu.br", Perfil.COZINHA));
        UsuarioResponseDTO local = usuarioService.cadastrar(
                new UsuarioRequestDTO("Bia", "bia@ifpe.edu.br", Perfil.COZINHA, ProvedorAutenticacao.LOCAL));

        assertThat(semCampo.provedorAutenticacao()).isEqualTo(ProvedorAutenticacao.GOOGLE);
        assertThat(local.provedorAutenticacao()).isEqualTo(ProvedorAutenticacao.LOCAL);
    }

    // Senha inicial gerada pelo sistema para conta local (#462).
    @Test
    void cadastroLocalDeveGravarSoOHashDaSenhaGeradaEEnviarPorEmail() {
        when(usuarioRepository.existsByEmail("local@ifpe.edu.br")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));
        when(geradorSenha.gerar()).thenReturn("SenhaGerada23456");
        when(passwordEncoder.encode("SenhaGerada23456")).thenReturn("hash-da-senha-gerada");

        UsuarioResponseDTO resposta = usuarioService.cadastrar(
                new UsuarioRequestDTO("Local", "local@ifpe.edu.br", Perfil.COZINHA, ProvedorAutenticacao.LOCAL));

        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(salvo.capture());
        assertThat(salvo.getValue().getSenhaHash()).isEqualTo("hash-da-senha-gerada");
        verify(conviteService).enviarConviteContaLocal(salvo.getValue(), "SenhaGerada23456");
        verify(conviteService, never()).enviarConvite(any());
        assertThat(resposta.possuiSenhaLocal()).isTrue();
        assertThat(resposta.conviteEnviado()).isTrue();
        assertThat(resposta.toString()).doesNotContain("SenhaGerada23456");
    }

    @Test
    void cadastroGoogleNaoDeveGerarSenha() {
        when(usuarioRepository.existsByEmail("google@ifpe.edu.br")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        UsuarioResponseDTO resposta = usuarioService.cadastrar(
                new UsuarioRequestDTO("Google", "google@ifpe.edu.br", Perfil.COZINHA));

        assertThat(resposta.possuiSenhaLocal()).isFalse();
        verify(conviteService).enviarConvite(any(Usuario.class));
        verify(conviteService, never()).enviarConviteContaLocal(any(), any());
        verifyNoInteractions(geradorSenha, passwordEncoder);
    }

    @Test
    void cadastroLocalDeveSerMantidoQuandoOEmailFalha() {
        when(usuarioRepository.existsByEmail("local@ifpe.edu.br")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));
        when(geradorSenha.gerar()).thenReturn("SenhaGerada23456");
        when(passwordEncoder.encode("SenhaGerada23456")).thenReturn("hash");
        doThrow(new EnvioEmailException(new RuntimeException("smtp fora")))
                .when(conviteService).enviarConviteContaLocal(any(), any());

        UsuarioResponseDTO resposta = usuarioService.cadastrar(
                new UsuarioRequestDTO("Local", "local@ifpe.edu.br", Perfil.COZINHA, ProvedorAutenticacao.LOCAL));

        assertThat(resposta.conviteEnviado()).isFalse();
        verify(usuarioRepository).save(any(Usuario.class));
    }

    @Test
    void reenvioParaContaLocalDeveGerarSenhaNovaELiberarOBloqueio() {
        UUID id = UUID.randomUUID();
        Usuario local = usuarioComId(id, "Local@IFPE.edu.br", Perfil.COZINHA, true);
        local.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        local.setSenhaHash("hash-antigo");
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(local));
        when(geradorSenha.gerar()).thenReturn("SenhaNova2345678");
        when(passwordEncoder.encode("SenhaNova2345678")).thenReturn("hash-novo");

        usuarioService.reenviarConvite(id);

        assertThat(local.getSenhaHash()).isEqualTo("hash-novo");
        verify(usuarioRepository).save(local);
        verify(tentativasLoginService).limpar("local@ifpe.edu.br");
        verify(conviteService).enviarConviteContaLocal(local, "SenhaNova2345678");
    }

    @Test
    void reenvioParaContaGoogleNaoDeveGerarSenha() {
        UUID id = UUID.randomUUID();
        Usuario google = usuarioComId(id, "google@ifpe.edu.br", Perfil.COZINHA, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(google));

        usuarioService.reenviarConvite(id);

        verify(conviteService).enviarConvite(google);
        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(geradorSenha, passwordEncoder);
    }

    @Test
    void reenvioDeveDeixarAFalhaDeEmailSubir() {
        UUID id = UUID.randomUUID();
        Usuario local = usuarioComId(id, "local@ifpe.edu.br", Perfil.COZINHA, true);
        local.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(local));
        when(geradorSenha.gerar()).thenReturn("SenhaNova2345678");
        doThrow(new EnvioEmailException(new RuntimeException("smtp fora")))
                .when(conviteService).enviarConviteContaLocal(any(), any());

        assertThrows(EnvioEmailException.class, () -> usuarioService.reenviarConvite(id));
    }

    @Test
    void deveInformarSeOUsuarioPossuiSenhaLocal() {
        UUID comSenha = UUID.randomUUID();
        UUID semSenha = UUID.randomUUID();
        Usuario usuarioComSenha = usuarioComId(comSenha, "com@ifpe.edu.br", Perfil.NUTRICIONISTA, true);
        usuarioComSenha.setSenhaHash("hash");
        when(usuarioRepository.findById(comSenha)).thenReturn(Optional.of(usuarioComSenha));
        when(usuarioRepository.findById(semSenha))
                .thenReturn(Optional.of(usuarioComId(semSenha, "sem@ifpe.edu.br", Perfil.COZINHA, true)));

        assertThat(usuarioService.buscarPorId(comSenha).possuiSenhaLocal()).isTrue();
        assertThat(usuarioService.buscarPorId(semSenha).possuiSenhaLocal()).isFalse();
    }

    @Test
    void edicaoSemMudancaDeveRegistrarNaAuditoriaQueNadaMudou() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "cozinha@ifpe.edu.br", Perfil.COZINHA, true);
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        usuarioService.editar(id, new UsuarioEdicaoDTO("Usuário COZINHA", Perfil.COZINHA), admin);

        verify(auditoriaService).registrar(AcaoAuditoria.USUARIO_EDITADO, id, "sem alterações");
    }

    @Test
    void naoDeveReenviarConviteParaUsuarioInativo() {
        UUID id = UUID.randomUUID();
        when(usuarioRepository.findById(id))
                .thenReturn(Optional.of(usuarioComId(id, "inativo@ifpe.edu.br", Perfil.COZINHA, false)));

        ConviteNaoPermitidoException erro = assertThrows(ConviteNaoPermitidoException.class,
                () -> usuarioService.reenviarConvite(id));

        assertThat(erro.getMessage()).contains("inativo");
        verifyNoInteractions(conviteService, auditoriaService);
    }

    @Test
    void naoDeveReenviarConviteParaQuemJaAcessou() {
        UUID id = UUID.randomUUID();
        Usuario usuario = usuarioComId(id, "ja.acessou@ifpe.edu.br", Perfil.COZINHA, true);
        usuario.setPrimeiroAcessoEm(Instant.parse("2026-11-01T10:00:00Z"));
        when(usuarioRepository.findById(id)).thenReturn(Optional.of(usuario));

        ConviteNaoPermitidoException erro = assertThrows(ConviteNaoPermitidoException.class,
                () -> usuarioService.reenviarConvite(id));

        assertThat(erro.getMessage()).contains("já acessou");
        verifyNoInteractions(conviteService, auditoriaService);
    }
}
