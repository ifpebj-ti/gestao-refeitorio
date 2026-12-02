package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.GoogleTokenValidator;
import br.ifpe.gestaorefeitorio.security.JwtService;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração ponta a ponta do CRUD de usuários (US03/#71), cobrindo
 * os critérios de aceite da #72: cadastro, edição, desativação e a restrição
 * de que só o perfil ADMIN acessa esses endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class UsuarioControllerIntegrationTest {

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
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @MockitoBean
    private GoogleTokenValidator googleTokenValidator;

    private Usuario criarUsuario(String email, Perfil perfil, boolean ativo) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(email);
        usuario.setPerfil(perfil);
        usuario.setAtivo(ativo);
        return usuarioRepository.save(usuario);
    }

    private String tokenPara(Usuario usuario) {
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private String tokenAdmin() {
        return tokenPara(criarUsuario("admin" + UUID.randomUUID() + "@ifpe.edu.br", Perfil.ADMIN, true));
    }

    @Test
    void deveRetornar201AoCadastrarUsuarioValido() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Ana Cozinha","email":"ana.nova@ifpe.edu.br","perfil":"COZINHA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ana.nova@ifpe.edu.br"))
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    void deveRetornar409AoCadastrarEmailDuplicado() throws Exception {
        String token = tokenAdmin();
        criarUsuario("duplicado@ifpe.edu.br", Perfil.COZINHA, true);

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Outro","email":"duplicado@ifpe.edu.br","perfil":"NUTRICIONISTA"}
                                """))
                .andExpect(status().isConflict());
    }

    // E-mail normalizado no cadastro e nos logins (#468).
    @Test
    void deveGravarEmailEmMinusculasAoCadastrar() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Bia Maiúscula","email":"Bia.Maiuscula@IFPE.edu.br","perfil":"COZINHA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("bia.maiuscula@ifpe.edu.br"));

        assertThat(usuarioRepository.findByEmail("bia.maiuscula@ifpe.edu.br")).isPresent();
    }

    @Test
    void deveRetornar409AoCadastrarMesmoEmailEmOutraCombinacaoDeMaiusculas() throws Exception {
        criarUsuario("repetido@ifpe.edu.br", Perfil.COZINHA, true);

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Outro","email":"REPETIDO@IFPE.edu.br","perfil":"NUTRICIONISTA"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void contaLocalCadastradaComMaiusculasDeveEntrarPorSenhaENaoPeloGoogle() throws Exception {
        String tokenAdmin = tokenAdmin();
        String resposta = mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Carla","email":"Carla.Local@IFPE.edu.br","perfil":"COZINHA",
                                 "provedorAutenticacao":"LOCAL"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.provedorAutenticacao").value("LOCAL"))
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(resposta, "$.id");

        // A senha inicial só vai por e-mail (#462); aqui ela é gravada direto, porque o foco é o e-mail com maiúsculas.
        Usuario carla = usuarioRepository.findById(java.util.UUID.fromString(id)).orElseThrow();
        carla.setSenhaHash(passwordEncoder.encode("senha-da-carla-123"));
        usuarioRepository.save(carla);

        mockMvc.perform(post("/api/auth/local")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"CARLA.local@ifpe.edu.br","senha":"senha-da-carla-123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("carla.local@ifpe.edu.br"));

        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setEmail("Carla.Local@IFPE.edu.br");
        when(googleTokenValidator.validar("token-google-carla")).thenReturn(payload);

        // Um provedor por conta (#464): a mesma resposta genérica de e-mail não cadastrado.
        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"token-google-carla"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void cadastroSemProvedorDeveCriarContaDoGoogleEOGetDeveInformarOProvedor() throws Exception {
        String token = tokenAdmin();
        String resposta = mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Dora","email":"dora.google@ifpe.edu.br","perfil":"NUTRICIONISTA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.provedorAutenticacao").value("GOOGLE"))
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(resposta, "$.id");

        mockMvc.perform(get("/api/usuarios/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provedorAutenticacao").value("GOOGLE"));
        mockMvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].provedorAutenticacao", id).value("GOOGLE"));
    }

    @Test
    void deveRetornar400AoCadastrarComProvedorInvalido() throws Exception {
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Eva","email":"eva@ifpe.edu.br","perfil":"COZINHA","provedorAutenticacao":"FACEBOOK"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400AoCadastrarComCorpoInvalido() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"","email":"","perfil":null}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveListarUsuarios() throws Exception {
        String token = tokenAdmin();
        criarUsuario("listagem@ifpe.edu.br", Perfil.COZINHA, true);

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void deveBuscarUsuarioPorId() throws Exception {
        String token = tokenAdmin();
        Usuario usuario = criarUsuario("busca@ifpe.edu.br", Perfil.NUTRICIONISTA, true);

        mockMvc.perform(get("/api/usuarios/" + usuario.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("busca@ifpe.edu.br"));
    }

    @Test
    void deveRetornar404AoBuscarIdInexistente() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(get("/api/usuarios/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveEditarUsuario() throws Exception {
        String token = tokenAdmin();
        Usuario usuario = criarUsuario("editar@ifpe.edu.br", Perfil.COZINHA, true);

        mockMvc.perform(patch("/api/usuarios/" + usuario.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Nome Editado","perfil":"NUTRICIONISTA"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Nome Editado"))
                .andExpect(jsonPath("$.perfil").value("NUTRICIONISTA"));
    }

    @Test
    void deveRetornar404AoEditarIdInexistente() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(patch("/api/usuarios/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Nome","perfil":"ADMIN"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveDesativarUsuarioENegarLoginDepois() throws Exception {
        String tokenAdmin = tokenAdmin();
        Usuario alvo = criarUsuario("desativar@ifpe.edu.br", Perfil.COZINHA, true);

        mockMvc.perform(patch("/api/usuarios/" + alvo.getId() + "/desativar?confirmacao=true")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setEmail("desativar@ifpe.edu.br");
        when(googleTokenValidator.validar("token-google-valido")).thenReturn(payload);

        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"token-google-valido"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar409AoTentarAutodesativar() throws Exception {
        Usuario admin = criarUsuario("autodesativar@ifpe.edu.br", Perfil.ADMIN, true);
        String token = tokenPara(admin);

        mockMvc.perform(patch("/api/usuarios/" + admin.getId() + "/desativar?confirmacao=true")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());
    }

    @Test
    void deveRetornar404AoDesativarIdInexistente() throws Exception {
        String token = tokenAdmin();

        mockMvc.perform(patch("/api/usuarios/" + UUID.randomUUID() + "/desativar?confirmacao=true")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar409AoAdminTentarRemoverOProprioPerfilDeAdmin() throws Exception {
        Usuario admin = criarUsuario("auto.rebaixamento@ifpe.edu.br", Perfil.ADMIN, true);
        String token = tokenPara(admin);

        mockMvc.perform(patch("/api/usuarios/" + admin.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Admin","perfil":"NUTRICIONISTA"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem")
                        .value("Um administrador não pode remover o próprio perfil de administrador"));

        assertThat(usuarioRepository.findById(admin.getId())).get()
                .extracting(Usuario::getPerfil).isEqualTo(Perfil.ADMIN);
    }

    @Test
    void devePermitirAoAdminEditarOProprioNome() throws Exception {
        Usuario admin = criarUsuario("admin.nome@ifpe.edu.br", Perfil.ADMIN, true);

        mockMvc.perform(patch("/api/usuarios/" + admin.getId())
                        .header("Authorization", "Bearer " + tokenPara(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Nome Novo do Admin","perfil":"ADMIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Nome Novo do Admin"))
                .andExpect(jsonPath("$.perfil").value("ADMIN"));
    }

    @Test
    void devePermitirAoAdminRebaixarOutroAdmin() throws Exception {
        Usuario outroAdmin = criarUsuario("outro.admin@ifpe.edu.br", Perfil.ADMIN, true);

        mockMvc.perform(patch("/api/usuarios/" + outroAdmin.getId())
                        .header("Authorization", "Bearer " + tokenAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Outro Admin","perfil":"NUTRICIONISTA"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("NUTRICIONISTA"));
    }

    @Test
    void deveReativarUsuarioEPermitirLoginDepois() throws Exception {
        Usuario alvo = criarUsuario("reativar@ifpe.edu.br", Perfil.COZINHA, false);

        mockMvc.perform(patch("/api/usuarios/" + alvo.getId() + "/reativar")
                        .header("Authorization", "Bearer " + tokenAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alvo.getId().toString()))
                .andExpect(jsonPath("$.ativo").value(true));

        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setEmail("reativar@ifpe.edu.br");
        when(googleTokenValidator.validar("token-google-reativado")).thenReturn(payload);

        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"token-google-reativado"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("reativar@ifpe.edu.br"));
    }

    @Test
    void reativarUsuarioJaAtivoDeveRetornar200SemAlterarNada() throws Exception {
        Usuario alvo = criarUsuario("ja.ativo@ifpe.edu.br", Perfil.NUTRICIONISTA, true);

        mockMvc.perform(patch("/api/usuarios/" + alvo.getId() + "/reativar")
                        .header("Authorization", "Bearer " + tokenAdmin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    void deveRetornar404AoReativarIdInexistente() throws Exception {
        mockMvc.perform(patch("/api/usuarios/" + UUID.randomUUID() + "/reativar")
                        .header("Authorization", "Bearer " + tokenAdmin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403AoReativarComPerfilNaoAdmin() throws Exception {
        Usuario alvo = criarUsuario("reativar.negado@ifpe.edu.br", Perfil.COZINHA, false);

        for (Perfil perfil : new Perfil[] { Perfil.NUTRICIONISTA, Perfil.COZINHA }) {
            Usuario usuario = criarUsuario(perfil.name().toLowerCase() + UUID.randomUUID() + "@ifpe.edu.br",
                    perfil, true);
            mockMvc.perform(patch("/api/usuarios/" + alvo.getId() + "/reativar")
                            .header("Authorization", "Bearer " + tokenPara(usuario)))
                    .andExpect(status().isForbidden());
        }

        assertThat(usuarioRepository.findById(alvo.getId())).get()
                .extracting(Usuario::isAtivo).isEqualTo(false);
    }

    @Test
    void deveRetornar401AoReativarSemToken() throws Exception {
        mockMvc.perform(patch("/api/usuarios/" + UUID.randomUUID() + "/reativar"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRetornar403QuandoPerfilNaoAdminAcessaUsuarios() throws Exception {
        Usuario cozinha = criarUsuario("cozinha.usuarios@ifpe.edu.br", Perfil.COZINHA, true);
        String token = tokenPara(cozinha);

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
