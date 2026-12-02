package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.TokenRevogado;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import br.ifpe.gestaorefeitorio.repository.TokenRevogadoRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.service.EmailService;
import br.ifpe.gestaorefeitorio.service.SessaoService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Revogação de sessões JWT (#460): o logout encerra só a sessão do token usado; senha redefinida ou removida,
 * conta desativada e perfil alterado encerram todas as sessões do usuário. Tokens anteriores à #460 continuam
 * valendo até expirar, para ninguém ser desconectado no deploy.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class RevogacaoSessaoIntegrationTest {

    private static final String SENHA = "senha-de-quem-entra-123";

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private TokenRevogadoRepository tokenRevogadoRepository;

    @Autowired
    private SessaoService sessaoService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailService emailService;

    @Value("${security.jwt.secret}")
    private String segredo;

    private Usuario criarContaLocal(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail("sessao-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        usuario.setProvedorAutenticacao(ProvedorAutenticacao.LOCAL);
        usuario.setSenhaHash(passwordEncoder.encode(SENHA));
        return usuarioRepository.save(usuario);
    }

    private String tokenAdmin() {
        Usuario admin = new Usuario();
        admin.setNome("Admin");
        admin.setEmail("admin-" + UUID.randomUUID() + "@ifpe.edu.br");
        admin.setPerfil(Perfil.ADMIN);
        admin.setAtivo(true);
        return jwtService.gerarToken(usuarioRepository.save(admin));
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token));
    }

    private ResultActions loginLocal(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/local")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + SENHA + "\"}"));
    }

    @Test
    void logoutDeveEncerrarSoASessaoDoTokenUsado() throws Exception {
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);
        String tabletA = jwtService.gerarToken(cozinha);
        String tabletB = jwtService.gerarToken(cozinha);

        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + tabletA))
                .andExpect(status().isNoContent());

        me(tabletA).andExpect(status().isUnauthorized());
        // Outro aparelho com a mesma conta continua logado.
        me(tabletB).andExpect(status().isOk());
    }

    @Test
    void logoutPeloCookieDeveRevogarOTokenDoCookie() throws Exception {
        Usuario nutricionista = criarContaLocal(Perfil.NUTRICIONISTA);
        Cookie sessao = loginLocal(nutricionista.getEmail()).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("token");

        mockMvc.perform(post("/api/auth/logout").cookie(sessao)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").cookie(sessao)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutSemTokenOuComTokenInvalidoNaoDeveFalhar() throws Exception {
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer nao-e-um-jwt"))
                .andExpect(status().isNoContent());
    }

    @Test
    void redefinirOuRemoverASenhaDeveEncerrarTodasAsSessoes() throws Exception {
        String admin = tokenAdmin();
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);
        String antes = jwtService.gerarToken(cozinha);

        mockMvc.perform(put("/api/usuarios/{id}/senha", cozinha.getId()).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        me(antes).andExpect(status().isUnauthorized());

        String depoisDaRedefinicao = jwtService.gerarToken(usuarioRepository.findById(cozinha.getId()).orElseThrow());
        me(depoisDaRedefinicao).andExpect(status().isOk());

        mockMvc.perform(delete("/api/usuarios/{id}/senha?confirmacao=true", cozinha.getId()).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        me(depoisDaRedefinicao).andExpect(status().isUnauthorized());
    }

    @Test
    void desativarEReativarNaoDeveRessuscitarOTokenAntigo() throws Exception {
        String admin = tokenAdmin();
        Usuario nutricionista = criarContaLocal(Perfil.NUTRICIONISTA);
        String antes = jwtService.gerarToken(nutricionista);

        mockMvc.perform(patch("/api/usuarios/{id}/desativar?confirmacao=true", nutricionista.getId())
                .header("Authorization", "Bearer " + admin)).andExpect(status().isOk());
        mockMvc.perform(patch("/api/usuarios/{id}/reativar", nutricionista.getId())
                .header("Authorization", "Bearer " + admin)).andExpect(status().isOk());

        me(antes).andExpect(status().isUnauthorized());
        loginLocal(nutricionista.getEmail()).andExpect(status().isOk());
    }

    @Test
    void mudarOPerfilDeveEncerrarAsSessoesMasMudarSoONomeNao() throws Exception {
        String admin = tokenAdmin();
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);
        String antes = jwtService.gerarToken(cozinha);

        mockMvc.perform(patch("/api/usuarios/{id}", cozinha.getId())
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Nome novo\",\"perfil\":\"COZINHA\"}"))
                .andExpect(status().isOk());
        me(antes).andExpect(status().isOk());

        mockMvc.perform(patch("/api/usuarios/{id}", cozinha.getId())
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Nome novo\",\"perfil\":\"NUTRICIONISTA\"}"))
                .andExpect(status().isOk());
        me(antes).andExpect(status().isUnauthorized());
    }

    @Test
    void cookieDeSessaoDeveDurarOMesmoQueOTokenDoPerfil() throws Exception {
        MockHttpServletResponse cozinha = loginLocal(criarContaLocal(Perfil.COZINHA).getEmail())
                .andExpect(status().isOk()).andReturn().getResponse();
        MockHttpServletResponse nutricionista = loginLocal(criarContaLocal(Perfil.NUTRICIONISTA).getEmail())
                .andExpect(status().isOk()).andReturn().getResponse();

        assertThat(cozinha.getCookie("token").getMaxAge()).isEqualTo(12 * 60 * 60);
        assertThat(nutricionista.getCookie("token").getMaxAge()).isEqualTo(24 * 60 * 60);
    }

    // Token de antes da #460, sem jti nem contador: continua valendo até expirar e não pode ser revogado sozinho.
    @Test
    void tokenAnteriorAMudancaDeveContinuarValendo() throws Exception {
        Usuario cozinha = criarContaLocal(Perfil.COZINHA);
        String antigo = Jwts.builder()
                .subject(cozinha.getEmail())
                .claim("perfil", "COZINHA")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8)))
                .compact();

        me(antigo).andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + antigo))
                .andExpect(status().isNoContent());
        me(antigo).andExpect(status().isOk());
    }

    @Test
    void limpezaDeveApagarSoOsRevogadosQueJaExpiraram() {
        UUID expirado = UUID.randomUUID();
        UUID vigente = UUID.randomUUID();
        tokenRevogadoRepository.save(new TokenRevogado(expirado, Instant.now().minusSeconds(60)));
        tokenRevogadoRepository.save(new TokenRevogado(vigente, Instant.now().plusSeconds(3600)));
        tokenRevogadoRepository.flush();

        assertThat(sessaoService.limparRevogadosExpirados()).isGreaterThanOrEqualTo(1);

        assertThat(tokenRevogadoRepository.existsById(expirado)).isFalse();
        assertThat(tokenRevogadoRepository.existsById(vigente)).isTrue();
    }
}
