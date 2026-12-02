package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.model.RegistroAuditoria;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import br.ifpe.gestaorefeitorio.repository.AuditoriaRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import br.ifpe.gestaorefeitorio.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Alterações do ADMIN em outras contas (#467): desativar e remover senha exigem confirmacao=true, e o dono da
 * conta recebe um aviso por e-mail na troca de perfil, na desativação e na remoção de senha.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class ConfirmacaoAvisoUsuarioIntegrationTest {

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private AuditoriaRepository auditoriaRepository;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private EmailService emailService;

    private String tokenAdmin;
    private Usuario alvo;

    @BeforeEach
    void preparar() {
        reset(emailService);
        tokenAdmin = jwtService.gerarToken(criarUsuario(Perfil.ADMIN));
        alvo = criarUsuario(Perfil.COZINHA);
        alvo.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        alvo.setSenhaHash("hash-da-senha");
        alvo = usuarioRepository.save(alvo);
    }

    private Usuario criarUsuario(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    private ResultActions comoAdmin(MockHttpServletRequestBuilder requisicao) throws Exception {
        return mockMvc.perform(requisicao.header("Authorization", "Bearer " + tokenAdmin));
    }

    private List<AcaoAuditoria> acoesNoAlvo() {
        return auditoriaRepository.findAll().stream()
                .filter(registro -> alvo.getId().equals(registro.getAlvoId()))
                .map(RegistroAuditoria::getAcao)
                .toList();
    }

    @Test
    void desativarSemConfirmacaoDeveResponder400SemMexerNaConta() throws Exception {
        for (String caminho : List.of("/desativar", "/desativar?confirmacao=false")) {
            comoAdmin(patch("/api/usuarios/" + alvo.getId() + caminho))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensagem").value(containsString("confirmacao=true")));
        }

        assertThat(usuarioRepository.findById(alvo.getId()).orElseThrow().isAtivo()).isTrue();
        assertThat(acoesNoAlvo()).isEmpty();
        verifyNoInteractions(emailService);
    }

    @Test
    void removerSenhaSemConfirmacaoDeveResponder400SemMexerNaSenha() throws Exception {
        comoAdmin(delete("/api/usuarios/" + alvo.getId() + "/senha"))
                .andExpect(status().isBadRequest());

        assertThat(usuarioRepository.findById(alvo.getId()).orElseThrow().getSenhaHash()).isEqualTo("hash-da-senha");
        assertThat(acoesNoAlvo()).isEmpty();
        verifyNoInteractions(emailService);
    }

    @Test
    void desativarConfirmadoDeveAvisarODonoERegistrarNaAuditoria() throws Exception {
        comoAdmin(patch("/api/usuarios/" + alvo.getId() + "/desativar?confirmacao=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        verify(emailService).enviar(eq(alvo.getEmail()), contains("desativada"), anyString());
        assertThat(acoesNoAlvo()).containsExactly(AcaoAuditoria.USUARIO_DESATIVADO);
    }

    @Test
    void removerSenhaConfirmadoDeveAvisarODonoERegistrarNaAuditoria() throws Exception {
        comoAdmin(delete("/api/usuarios/" + alvo.getId() + "/senha?confirmacao=true"))
                .andExpect(status().isNoContent());

        assertThat(usuarioRepository.findById(alvo.getId()).orElseThrow().getSenhaHash()).isNull();
        verify(emailService).enviar(eq(alvo.getEmail()), contains("senha foi removida"), anyString());
        assertThat(acoesNoAlvo()).containsExactly(AcaoAuditoria.SENHA_REMOVIDA);
    }

    @Test
    void trocaDePerfilDeveAvisarODonoComOPerfilAnteriorEONovo() throws Exception {
        comoAdmin(patch("/api/usuarios/" + alvo.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Usuário COZINHA\",\"perfil\":\"NUTRICIONISTA\"}"))
                .andExpect(status().isOk());

        verify(emailService).enviar(eq(alvo.getEmail()), contains("perfil"), contains("de COZINHA para NUTRICIONISTA"));
        assertThat(acoesNoAlvo()).containsExactly(AcaoAuditoria.USUARIO_EDITADO);
    }

    @Test
    void falhaNoEmailDeAvisoNaoDeveDesfazerADesativacao() throws Exception {
        doThrow(new EnvioEmailException(new RuntimeException("SMTP fora do ar")))
                .when(emailService).enviar(anyString(), anyString(), anyString());

        comoAdmin(patch("/api/usuarios/" + alvo.getId() + "/desativar?confirmacao=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        assertThat(usuarioRepository.findById(alvo.getId()).orElseThrow().isAtivo()).isFalse();
        assertThat(acoesNoAlvo()).containsExactly(AcaoAuditoria.USUARIO_DESATIVADO);
    }
}
