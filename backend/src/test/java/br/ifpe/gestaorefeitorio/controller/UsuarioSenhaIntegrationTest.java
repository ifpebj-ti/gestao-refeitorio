package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import br.ifpe.gestaorefeitorio.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Redefinição (#463) e remoção (#367) da senha local pelo ADMIN, ponta a ponta com o login por e-mail e senha.
 * A senha nova é lida do e-mail capturado no EmailService: é a única cópia dela, e o ADMIN nunca a vê.
 * Cada teste usa e-mails próprios porque o bloqueio de tentativas vive no contexto Spring compartilhado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class UsuarioSenhaIntegrationTest {

    private static final String SENHA_ATUAL = "senha-atual-da-conta";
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

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailService emailService;

    @BeforeEach
    void limparEmails() {
        reset(emailService);
    }

    private Usuario criarUsuario(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    // Conta local que já entra com SENHA_ATUAL, como uma conta em uso.
    private Usuario criarContaLocal(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Conta local " + perfil);
        usuario.setEmail("local-" + perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        usuario.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        usuario.setSenhaHash(passwordEncoder.encode(SENHA_ATUAL));
        return usuarioRepository.save(usuario);
    }

    private String tokenPara(Perfil perfil) {
        Usuario usuario = criarUsuario(perfil);
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private ResultActions redefinirSenha(String token, UUID id) throws Exception {
        return mockMvc.perform(put("/api/usuarios/{id}/senha", id).header("Authorization", "Bearer " + token));
    }

    private ResultActions login(String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/auth/local")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","senha":"%s"}
                        """.formatted(email, senha)));
    }

    private ResultActions buscar(String token, UUID id) throws Exception {
        return mockMvc.perform(get("/api/usuarios/{id}", id).header("Authorization", "Bearer " + token));
    }

    private String senhaEnviadaPara(String email) {
        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq(email), eq("[Gestão Refeitório] Sua senha foi redefinida"), corpo.capture());
        Matcher senha = SENHA_NO_EMAIL.matcher(corpo.getValue());
        assertThat(senha.find()).as("o e-mail deveria trazer a senha nova").isTrue();
        return senha.group(1);
    }

    @Test
    void deveRedefinirSenhaEnviandoANovaPorEmailEInvalidarAAnterior() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);
        Usuario nutricionista = criarContaLocal(Perfil.NUTRICIONISTA);

        String corpoResposta = redefinirSenha(admin, nutricionista.getId())
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getContentAsString();
        String senhaNova = senhaEnviadaPara(nutricionista.getEmail());

        assertThat(corpoResposta).isEmpty();
        assertThat(senhaNova).isNotEqualTo(SENHA_ATUAL);
        login(nutricionista.getEmail(), SENHA_ATUAL).andExpect(status().isUnauthorized());
        login(nutricionista.getEmail(), senhaNova)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("NUTRICIONISTA"));
        buscar(admin, nutricionista.getId())
                .andExpect(jsonPath("$.possuiSenhaLocal").value(true))
                .andExpect(content().string(not(containsString(senhaNova))));
    }

    // Cliente antigo que ainda manda a senha digitada pelo ADMIN: o corpo é ignorado.
    @Test
    void deveIgnorarSenhaEnviadaNoCorpo() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);

        mockMvc.perform(put("/api/usuarios/{id}/senha", cozinha.getId())
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senha\":\"digitada-pelo-admin\"}"))
                .andExpect(status().isNoContent());

        login(cozinha.getEmail(), "digitada-pelo-admin").andExpect(status().isUnauthorized());
        login(cozinha.getEmail(), senhaEnviadaPara(cozinha.getEmail())).andExpect(status().isOk());
    }

    @Test
    void deveResponder503EManterASenhaAnteriorQuandoOEmailFalha() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);
        doThrow(new EnvioEmailException(new RuntimeException("smtp fora")))
                .when(emailService).enviar(eq(cozinha.getEmail()), anyString(), anyString());

        redefinirSenha(admin, cozinha.getId())
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensagem").value("Não foi possível enviar o e-mail no momento"));

        login(cozinha.getEmail(), SENHA_ATUAL).andExpect(status().isOk());
    }

    @Test
    void deveLiberarOBloqueioDeTentativasAoRedefinirASenha() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);
        Usuario nutricionista = criarContaLocal(Perfil.NUTRICIONISTA);
        for (int i = 0; i < 5; i++) {
            login(nutricionista.getEmail(), "senha-errada-123").andExpect(status().isUnauthorized());
        }
        login(nutricionista.getEmail(), SENHA_ATUAL).andExpect(status().isTooManyRequests());

        redefinirSenha(admin, nutricionista.getId()).andExpect(status().isNoContent());

        login(nutricionista.getEmail(), senhaEnviadaPara(nutricionista.getEmail())).andExpect(status().isOk());
    }

    @Test
    void deveRetornar409ParaContaDoGoogleSemEnviarEmail() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);
        Usuario contaGoogle = criarUsuario(Perfil.NUTRICIONISTA);

        redefinirSenha(admin, contaGoogle.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Esta conta entra pelo Google e não pode ter senha local"));
        mockMvc.perform(delete("/api/usuarios/{id}/senha?confirmacao=true", contaGoogle.getId())
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict());

        verify(emailService, never()).enviar(anyString(), anyString(), anyString());
        buscar(admin, contaGoogle.getId())
                .andExpect(jsonPath("$.possuiSenhaLocal").value(false))
                .andExpect(jsonPath("$.provedorAutenticacao").value("GOOGLE"));
    }

    @Test
    void deveRetornar404ParaUsuarioInexistente() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);

        redefinirSenha(admin, UUID.randomUUID()).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/usuarios/{id}/senha?confirmacao=true", UUID.randomUUID())
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403ParaPerfilSemPermissaoE401SemToken() throws Exception {
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);

        redefinirSenha(tokenPara(Perfil.NUTRICIONISTA), cozinha.getId()).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/usuarios/{id}/senha", cozinha.getId())).andExpect(status().isUnauthorized());

        verify(emailService, never()).enviar(anyString(), anyString(), anyString());
        login(cozinha.getEmail(), SENHA_ATUAL).andExpect(status().isOk());
    }

    @Test
    void deveRemoverSenhaEImpedirOLoginLocal() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);

        mockMvc.perform(delete("/api/usuarios/{id}/senha?confirmacao=true", cozinha.getId())
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());

        login(cozinha.getEmail(), SENHA_ATUAL).andExpect(status().isUnauthorized());
        buscar(admin, cozinha.getId()).andExpect(jsonPath("$.possuiSenhaLocal").value(false));
    }

    @Test
    void deveInformarPossuiSenhaLocalEProvedorNaListagemSemExporOHash() throws Exception {
        String admin = tokenPara(Perfil.ADMIN);
        Usuario comSenha = criarContaLocal(Perfil.NUTRICIONISTA);
        Usuario semSenha = criarUsuario(Perfil.COZINHA);

        mockMvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].possuiSenhaLocal", comSenha.getId()).value(true))
                .andExpect(jsonPath("$[?(@.id == '%s')].possuiSenhaLocal", semSenha.getId()).value(false))
                .andExpect(jsonPath("$[?(@.id == '%s')].provedorAutenticacao", comSenha.getId()).value("LOCAL"))
                .andExpect(jsonPath("$[?(@.id == '%s')].provedorAutenticacao", semSenha.getId()).value("GOOGLE"))
                .andExpect(content().string(not(containsString("senhaHash"))));
    }
}
