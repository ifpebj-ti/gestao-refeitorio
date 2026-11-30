package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Limite de requisições por usuário (#487), reduzido a 3 por minuto só nesta classe. Cada teste usa um usuário
 * próprio, porque os contadores vivem no contexto Spring compartilhado entre os testes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = "app.limite-requisicoes.por-minuto=3")
class LimiteRequisicoesIntegrationTest {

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

    private String tokenNovo(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail("limite-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        usuarioRepository.save(usuario);
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private ResultActions produtos(String token) throws Exception {
        return mockMvc.perform(get("/api/produtos").header("Authorization", "Bearer " + token));
    }

    @Test
    void deveResponder429ComRetryAfterAcimaDoLimite() throws Exception {
        String token = tokenNovo(Perfil.COZINHA);
        for (int i = 0; i < 3; i++) {
            produtos(token).andExpect(status().isOk());
        }

        MockHttpServletResponse resposta = produtos(token)
                .andExpect(status().isTooManyRequests())
                .andReturn().getResponse();

        long retryAfter = Long.parseLong(resposta.getHeader("Retry-After"));
        assertThat(retryAfter).isBetween(1L, 60L);
        assertThat(resposta.getContentType()).isEqualToIgnoringCase("application/json;charset=UTF-8");
        assertThat(new String(resposta.getContentAsByteArray(), StandardCharsets.UTF_8))
                .contains("Muitas requisições em pouco tempo");
    }

    @Test
    void outroUsuarioNaoDeveSerAfetado() throws Exception {
        String esgotado = tokenNovo(Perfil.COZINHA);
        for (int i = 0; i < 4; i++) {
            produtos(esgotado);
        }

        produtos(tokenNovo(Perfil.NUTRICIONISTA)).andExpect(status().isOk());
    }

    @Test
    void requisicoesSemLoginNaoContam() throws Exception {
        for (int i = 0; i < 6; i++) {
            mockMvc.perform(get("/api/cardapio-semanal/mural")).andExpect(status().isNoContent());
            mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        }
    }
}
