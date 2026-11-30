package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.service.EmailService;
import org.junit.jupiter.api.Test;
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

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bloqueio de login por e-mail e IP (#507), ponta a ponta. O IP chega como o Nginx o repassa (X-Real-IP, com a
 * conexão vindo da rede interna) ou, num teste, direto pelo endereço da conexão. Cada teste usa contas próprias,
 * porque os contadores vivem no contexto Spring compartilhado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class BloqueioLoginPorIpIntegrationTest {

    private static final String SENHA = "senha-certa-da-conta";
    private static final String NGINX = "172.18.0.5";

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailService emailService;

    private String criarConta(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Conta " + perfil);
        usuario.setEmail("bloqueio-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        usuario.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        usuario.setSenhaHash(passwordEncoder.encode(SENHA));
        return usuarioRepository.save(usuario).getEmail();
    }

    // Requisição como o Nginx a entrega: conexão da rede interna e o IP real no X-Real-IP.
    private ResultActions loginPeloNginx(String email, String senha, String ipReal) throws Exception {
        return mockMvc.perform(post("/api/auth/local")
                .with(request -> {
                    request.setRemoteAddr(NGINX);
                    return request;
                })
                .header("X-Real-IP", ipReal)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"));
    }

    @Test
    void errosDeUmIpNaoDevemTravarODonoDaContaEmOutroIp() throws Exception {
        String admin = criarConta(Perfil.ADMIN);
        for (int i = 0; i < 5; i++) {
            loginPeloNginx(admin, "senha-errada-123", "203.0.113.10").andExpect(status().isUnauthorized());
        }

        loginPeloNginx(admin, SENHA, "203.0.113.10")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        loginPeloNginx(admin, SENHA, "198.51.100.20").andExpect(status().isOk());
    }

    // Conexão de fora com X-Real-IP trocado a cada vez: o cabeçalho é ignorado e o bloqueio acontece mesmo assim.
    @Test
    void cabecalhoDeIpVindoDeForaNaoDeveEscaparDoBloqueio() throws Exception {
        String conta = criarConta(Perfil.NUTRICIONISTA);
        for (int i = 0; i < 5; i++) {
            int tentativa = i;
            mockMvc.perform(post("/api/auth/local")
                            .with(request -> {
                                request.setRemoteAddr("203.0.113.77");
                                return request;
                            })
                            .header("X-Real-IP", "10.0.0." + tentativa)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + conta + "\",\"senha\":\"senha-errada-123\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/local")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.77");
                            return request;
                        })
                        .header("X-Real-IP", "10.0.0.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + conta + "\",\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void tentativasEspalhadasEmVariosIpsDevemBloquearAContaEAvisarOAdmin() throws Exception {
        String adminQueRecebe = criarConta(Perfil.ADMIN);
        String alvo = criarConta(Perfil.COZINHA);
        // 5 IPs com 4 erros cada: nenhum chega ao limite por IP, mas a conta chega a 20.
        for (int ip = 1; ip <= 5; ip++) {
            for (int i = 0; i < 4; i++) {
                loginPeloNginx(alvo, "senha-errada-123", "203.0.113." + ip).andExpect(status().isUnauthorized());
            }
        }

        loginPeloNginx(alvo, SENHA, "198.51.100.200").andExpect(status().isTooManyRequests());
        verify(emailService).enviar(eq(adminQueRecebe), anyString(), contains(alvo));
    }
}
