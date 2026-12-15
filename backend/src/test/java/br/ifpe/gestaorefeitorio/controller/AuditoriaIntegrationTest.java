package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.OrigemMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import br.ifpe.gestaorefeitorio.model.enums.TipoMovimentacao;
import br.ifpe.gestaorefeitorio.repository.LocalArmazenamentoRepository;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Trilha de auditoria e anonimização de contas (#470): as ações do ADMIN e os eventos de login ficam registrados
 * e consultáveis só pelo ADMIN; a anonimização apaga nome e e-mail sem quebrar o histórico de estoque.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class AuditoriaIntegrationTest {

    private static final String SENHA = "senha-correta-123";
    private static final ZoneId FUSO = ZoneId.of("America/Recife");

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private LocalArmazenamentoRepository localArmazenamentoRepository;

    @Autowired
    private MovimentacaoRepository movimentacaoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private EntityManager entityManager;

    private Usuario admin;
    private String tokenAdmin;

    @BeforeEach
    void preparar() {
        admin = criarUsuario(Perfil.ADMIN, ProvedorAutenticacao.GOOGLE);
        tokenAdmin = jwtService.gerarToken(admin);
    }

    private Usuario criarUsuario(Perfil perfil, ProvedorAutenticacao provedor) {
        Usuario usuario = new Usuario();
        usuario.setNome("Conta " + perfil);
        usuario.setEmail("auditoria-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        usuario.setProvedorAutenticacao(provedor);
        if (provedor == ProvedorAutenticacao.LOCAL) {
            usuario.setSenhaHash(passwordEncoder.encode(SENHA));
        }
        return usuarioRepository.save(usuario);
    }

    private ResultActions comoAdmin(MockHttpServletRequestBuilder req) throws Exception {
        return mockMvc.perform(req.header("Authorization", "Bearer " + tokenAdmin));
    }

    private ResultActions auditoriaDoAlvo(UUID alvoId) throws Exception {
        return comoAdmin(get("/api/auditoria").param("alvoId", alvoId.toString()).param("sort", "ocorridoEm,asc"));
    }

    private ResultActions loginLocal(String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/auth/local")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","senha":"%s"}
                        """.formatted(email, senha)));
    }

    @Test
    void acoesDoAdminSobreUmaContaDevemFicarNaTrilha() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA, ProvedorAutenticacao.GOOGLE);
        String base = "/api/usuarios/" + cozinha.getId();

        comoAdmin(patch(base).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Outro nome\",\"perfil\":\"NUTRICIONISTA\"}"))
                .andExpect(status().isOk());
        comoAdmin(patch(base + "/desativar?confirmacao=true")).andExpect(status().isOk());
        comoAdmin(patch(base + "/reativar")).andExpect(status().isOk());

        auditoriaDoAlvo(cozinha.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].acao")
                        .value(contains("USUARIO_EDITADO", "USUARIO_DESATIVADO", "USUARIO_REATIVADO")))
                .andExpect(jsonPath("$.content[0].detalhe").value("perfil COZINHA para NUTRICIONISTA, nome alterado"))
                .andExpect(jsonPath("$.content[0].atorId").value(admin.getId().toString()))
                .andExpect(jsonPath("$.content[0].atorNome").value("Conta ADMIN"))
                .andExpect(jsonPath("$.content[0].alvoTipo").value("USUARIO"))
                .andExpect(jsonPath("$.content[0].alvoNome").value("Outro nome"));
    }

    @Test
    void cadastroDeveRegistrarPerfilEProvedorSemDadosPessoais() throws Exception {
        String email = "novo-" + UUID.randomUUID() + "@ifpe.edu.br";
        String id = com.jayway.jsonpath.JsonPath.read(comoAdmin(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fulana\",\"email\":\"%s\",\"perfil\":\"COZINHA\"}".formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");

        auditoriaDoAlvo(UUID.fromString(id))
                .andExpect(jsonPath("$.content[0].acao").value("USUARIO_CADASTRADO"))
                .andExpect(jsonPath("$.content[0].detalhe").value("perfil COZINHA, provedor GOOGLE"));
    }

    @Test
    void loginComSucessoEFalhaDevemFicarNaTrilha() throws Exception {
        Usuario local = criarUsuario(Perfil.NUTRICIONISTA, ProvedorAutenticacao.LOCAL);

        loginLocal(local.getEmail(), "senha-errada-123").andExpect(status().isUnauthorized());
        loginLocal(local.getEmail(), SENHA).andExpect(status().isOk());

        auditoriaDoAlvo(local.getId())
                .andExpect(jsonPath("$.content[*].acao").value(contains("LOGIN_FALHA", "LOGIN_SUCESSO")))
                // Na falha ninguém está autenticado; no sucesso, o próprio usuário é o ator.
                .andExpect(jsonPath("$.content[0].atorId").doesNotExist())
                .andExpect(jsonPath("$.content[1].atorId").value(local.getId().toString()));
    }

    @Test
    void bloqueioPorTentativasDeveFicarNaTrilha() throws Exception {
        Usuario local = criarUsuario(Perfil.COZINHA, ProvedorAutenticacao.LOCAL);
        for (int i = 0; i < 5; i++) {
            loginLocal(local.getEmail(), "senha-errada-123");
        }

        comoAdmin(get("/api/auditoria").param("alvoId", local.getId().toString()).param("acao", "LOGIN_BLOQUEADO"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void consultaDeveAplicarOsFiltros() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA, ProvedorAutenticacao.GOOGLE);
        comoAdmin(patch("/api/usuarios/" + cozinha.getId() + "/desativar?confirmacao=true")).andExpect(status().isOk());

        comoAdmin(get("/api/auditoria").param("atorId", admin.getId().toString())
                .param("acao", "USUARIO_DESATIVADO"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].alvoId").value(cozinha.getId().toString()));

        LocalDate hoje = LocalDate.now(FUSO);
        comoAdmin(get("/api/auditoria").param("alvoId", cozinha.getId().toString())
                .param("dataInicio", hoje.toString()).param("dataFim", hoje.toString()))
                .andExpect(jsonPath("$.content", hasSize(1)));
        comoAdmin(get("/api/auditoria").param("alvoId", cozinha.getId().toString())
                .param("dataInicio", hoje.plusDays(1).toString()))
                .andExpect(jsonPath("$.content", hasSize(0)));

        comoAdmin(get("/api/auditoria").param("acao", "ACAO_INEXISTENTE")).andExpect(status().isBadRequest());
        comoAdmin(get("/api/auditoria").param("dataInicio", "1900-01-01")).andExpect(status().isBadRequest());
    }

    // Sem page, a consulta começa na página 0; com page, vem a página pedida.
    @Test
    void consultaDevePaginarAPartirDaPaginaInformada() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA, ProvedorAutenticacao.GOOGLE);
        comoAdmin(patch("/api/usuarios/" + cozinha.getId() + "/desativar?confirmacao=true")).andExpect(status().isOk());
        comoAdmin(patch("/api/usuarios/" + cozinha.getId() + "/reativar")).andExpect(status().isOk());

        comoAdmin(get("/api/auditoria").param("alvoId", cozinha.getId().toString()).param("size", "1"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)));
        comoAdmin(get("/api/auditoria").param("alvoId", cozinha.getId().toString())
                .param("page", "1").param("size", "1"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)));
        comoAdmin(get("/api/auditoria").param("alvoId", cozinha.getId().toString())
                .param("page", "2").param("size", "1"))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void soOAdminConsultaATrilha() throws Exception {
        for (Perfil perfil : new Perfil[] { Perfil.NUTRICIONISTA, Perfil.COZINHA }) {
            String token = jwtService.gerarToken(criarUsuario(perfil, ProvedorAutenticacao.GOOGLE));
            mockMvc.perform(get("/api/auditoria").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/auditoria")).andExpect(status().isUnauthorized());
    }

    @Test
    void anonimizacaoDeveApagarDadosPessoaisEManterOHistorico() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA, ProvedorAutenticacao.LOCAL);
        String emailOriginal = cozinha.getEmail();
        String tokenAntigo = jwtService.gerarToken(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);
        String base = "/api/usuarios/" + cozinha.getId();

        comoAdmin(post(base + "/anonimizar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Desative a conta antes de anonimizá-la"));

        comoAdmin(patch(base + "/desativar?confirmacao=true")).andExpect(status().isOk());
        comoAdmin(post(base + "/anonimizar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Usuário anonimizado"))
                .andExpect(jsonPath("$.email").value("anonimizado-" + cozinha.getId() + "@anonimizado.invalid"))
                .andExpect(jsonPath("$.possuiSenhaLocal").value(false))
                .andExpect(jsonPath("$.anonimizadoEm").exists());

        // O histórico de estoque continua ligado à mesma conta.
        entityManager.flush();
        entityManager.clear();
        Movimentacao relida = movimentacaoRepository.findById(movimentacao.getId()).orElseThrow();
        assertThat(relida.getResponsavel().getId()).isEqualTo(cozinha.getId());
        assertThat(relida.getResponsavel().getNome()).isEqualTo("Usuário anonimizado");

        // A sessão anterior acabou, e o e-mail original pode ser usado num cadastro novo.
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenAntigo))
                .andExpect(status().isUnauthorized());
        comoAdmin(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Nova conta\",\"email\":\"%s\",\"perfil\":\"COZINHA\"}".formatted(emailOriginal)))
                .andExpect(status().isCreated());

        auditoriaDoAlvo(cozinha.getId())
                .andExpect(jsonPath("$.content[*].acao").value(contains("USUARIO_DESATIVADO", "USUARIO_ANONIMIZADO")))
                .andExpect(jsonPath("$.content[1].alvoNome").value("Usuário anonimizado"));
    }

    @Test
    void contaAnonimizadaNaoPodeSerAlteradaNemReativada() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA, ProvedorAutenticacao.LOCAL);
        String base = "/api/usuarios/" + cozinha.getId();
        comoAdmin(patch(base + "/desativar?confirmacao=true")).andExpect(status().isOk());
        comoAdmin(post(base + "/anonimizar")).andExpect(status().isOk());

        comoAdmin(post(base + "/anonimizar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("A conta já foi anonimizada"));
        comoAdmin(patch(base + "/reativar")).andExpect(status().isConflict());
        comoAdmin(patch(base).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Nome de volta\",\"perfil\":\"COZINHA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", startsWith("A conta foi anonimizada")));
        comoAdmin(post(base + "/convite")).andExpect(status().isConflict());
        comoAdmin(put(base + "/senha")).andExpect(status().isConflict());

        comoAdmin(post("/api/usuarios/" + UUID.randomUUID() + "/anonimizar")).andExpect(status().isNotFound());
    }

    private Movimentacao criarMovimentacao(Usuario responsavel) {
        Produto produto = new Produto();
        produto.setNome("Arroz auditoria " + UUID.randomUUID());
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        produto = produtoRepository.save(produto);
        LocalArmazenamento local = new LocalArmazenamento();
        local.setNome("Local " + UUID.randomUUID());
        local = localArmazenamentoRepository.save(local);

        Movimentacao movimentacao = new Movimentacao();
        movimentacao.setProduto(produto);
        movimentacao.setLocal(local);
        movimentacao.setTipo(TipoMovimentacao.ENTRADA);
        movimentacao.setOrigem(OrigemMovimentacao.EXTERNA);
        movimentacao.setQuantidade(new BigDecimal("10"));
        movimentacao.setValor(new BigDecimal("50.00"));
        movimentacao.setData(LocalDate.now());
        movimentacao.setResponsavel(responsavel);
        return movimentacaoRepository.save(movimentacao);
    }
}
