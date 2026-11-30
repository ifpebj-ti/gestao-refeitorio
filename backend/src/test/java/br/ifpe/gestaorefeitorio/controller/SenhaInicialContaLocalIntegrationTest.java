package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import br.ifpe.gestaorefeitorio.service.EmailService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Senha inicial das contas locais (#462), ponta a ponta: o login é feito com a senha que de fato saiu no
 * e-mail (capturado do EmailService), e a resposta da API nunca a contém. Sem @Transactional de propósito,
 * para o reenvio com falha de SMTP desfazer a própria transação como em produção.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class SenhaInicialContaLocalIntegrationTest {

    private static final Pattern SENHA_NO_EMAIL = Pattern.compile("Senha: (\\S+)");

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private EmailService emailService;

    private String tokenAdmin;

    @BeforeEach
    void setUp() {
        reset(emailService);
        Usuario admin = new Usuario();
        admin.setNome("Admin");
        admin.setEmail("admin-" + UUID.randomUUID() + "@ifpe.edu.br");
        admin.setPerfil(Perfil.ADMIN);
        admin.setAtivo(true);
        usuarioRepository.save(admin);
        tokenAdmin = jwtService.gerarToken(admin.getEmail(), admin.getPerfil().name());
    }

    private String emailUnico() {
        return "local-" + UUID.randomUUID() + "@ifpe.edu.br";
    }

    private ResultActions cadastrar(String email, String provedor) throws Exception {
        String campoProvedor = provedor == null ? "" : ",\"provedorAutenticacao\":\"" + provedor + "\"";
        return mockMvc.perform(post("/api/usuarios")
                .header("Authorization", "Bearer " + tokenAdmin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Teste\",\"email\":\"" + email + "\",\"perfil\":\"COZINHA\"" + campoProvedor + "}"));
    }

    // Última senha enviada por e-mail para o destinatário.
    private String senhaEnviadaPara(String email) {
        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).enviar(eq(email), anyString(), corpo.capture());
        Matcher senha = SENHA_NO_EMAIL.matcher(corpo.getValue());
        assertThat(senha.find()).as("o e-mail deveria trazer a senha").isTrue();
        return senha.group(1);
    }

    private ResultActions login(String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/auth/local")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"));
    }

    private String idDe(ResultActions resposta) throws Exception {
        return JsonPath.read(resposta.andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Test
    void cadastroLocalDeveEnviarSenhaQueFuncionaNoLoginSemDevolveLaNaResposta() throws Exception {
        String email = emailUnico();

        String corpoResposta = cadastrar(email, "LOCAL")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.possuiSenhaLocal").value(true))
                .andExpect(jsonPath("$.conviteEnviado").value(true))
                .andReturn().getResponse().getContentAsString();
        String senha = senhaEnviadaPara(email);

        assertThat(corpoResposta).doesNotContain(senha);
        login(email, senha).andExpect(status().isOk());
    }

    @Test
    void cadastroLocalDeveSerMantidoComConviteEnviadoFalsoQuandoOSmtpFalha() throws Exception {
        String email = emailUnico();
        doThrow(new EnvioEmailException(new RuntimeException("smtp fora")))
                .when(emailService).enviar(eq(email), anyString(), anyString());

        cadastrar(email, "LOCAL")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conviteEnviado").value(false))
                .andExpect(jsonPath("$.possuiSenhaLocal").value(true));

        assertThat(usuarioRepository.findByEmail(email)).isPresent();
    }

    @Test
    void reenvioDeveTrocarASenhaDaContaLocal() throws Exception {
        String email = emailUnico();
        String id = idDe(cadastrar(email, "LOCAL").andExpect(status().isCreated()));
        String senhaAntiga = senhaEnviadaPara(email);

        mockMvc.perform(post("/api/usuarios/" + id + "/convite").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNoContent());
        String senhaNova = senhaEnviadaPara(email);

        assertThat(senhaNova).isNotEqualTo(senhaAntiga);
        login(email, senhaAntiga).andExpect(status().isUnauthorized());
        login(email, senhaNova).andExpect(status().isOk());
    }

    @Test
    void reenvioComFalhaDeSmtpDeveResponder503EManterASenhaAnterior() throws Exception {
        String email = emailUnico();
        String id = idDe(cadastrar(email, "LOCAL").andExpect(status().isCreated()));
        String senhaAntiga = senhaEnviadaPara(email);
        doThrow(new EnvioEmailException(new RuntimeException("smtp fora")))
                .when(emailService).enviar(eq(email), anyString(), anyString());

        mockMvc.perform(post("/api/usuarios/" + id + "/convite").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isServiceUnavailable());

        doNothing().when(emailService).enviar(any(), any(), any());
        login(email, senhaAntiga).andExpect(status().isOk());
    }

    @Test
    void cadastroGoogleNaoDeveGerarSenhaNemMandaLaNoEmail() throws Exception {
        String email = emailUnico();

        cadastrar(email, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.provedorAutenticacao").value("GOOGLE"))
                .andExpect(jsonPath("$.possuiSenhaLocal").value(false));

        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq(email), anyString(), corpo.capture());
        assertThat(corpo.getValue()).contains("Entrar com Google").doesNotContain("Senha:");
    }
}
