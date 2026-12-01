package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.LocalArmazenamentoRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Limites de tamanho dos campos de escrita alinhados às colunas do banco (#486): no limite a escrita passa,
 * um acima responde 400 com a mensagem do campo, nunca 500.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class LimitesEntradaIntegrationTest {

    private static final String QUANTIDADE_MAXIMA = "999999999.999";
    private static final String QUANTIDADE_ACIMA = "1000000000";
    private static final String VALOR_MAXIMO = "9999999999.99";
    private static final String VALOR_ACIMA = "10000000000";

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
    private JwtService jwtService;

    private String tokenNutricionista;
    private String tokenAdmin;
    private Produto produto;
    private LocalArmazenamento local;

    @BeforeEach
    void preparar() {
        tokenNutricionista = tokenPara(Perfil.NUTRICIONISTA);
        tokenAdmin = tokenPara(Perfil.ADMIN);
        produto = new Produto();
        produto.setNome("Produto limites " + UUID.randomUUID());
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        produto = produtoRepository.save(produto);
        local = new LocalArmazenamento();
        local.setNome("Local " + UUID.randomUUID());
        local = localArmazenamentoRepository.save(local);
    }

    private String tokenPara(Perfil perfil) {
        return jwtService.gerarToken(criarUsuario(perfil));
    }

    private Usuario criarUsuario(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(perfil + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    private static String texto(int tamanho) {
        return "a".repeat(tamanho);
    }

    private ResultActions enviar(MockHttpServletRequestBuilder requisicao, String token, String json) throws Exception {
        return mockMvc.perform(requisicao
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions cadastrarProduto(String nome, String categoria, String unidade, String valor) throws Exception {
        return enviar(post("/api/produtos"), tokenNutricionista, """
                {"nome":"%s","categoria":"%s","unidadeMedida":"%s","valorReferencia":%s}
                """.formatted(nome, categoria, unidade, valor));
    }

    private ResultActions registrarEntrada(String quantidade, String valor, String fornecedor) throws Exception {
        return enviar(post("/api/movimentacoes/entrada"), tokenNutricionista, """
                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"2026-01-10","origem":"EXTERNA",
                 "valor":%s,"fornecedor":"%s"}
                """.formatted(produto.getId(), local.getId(), quantidade, valor, fornecedor));
    }

    private ResultActions registrarProducao(String quantidade, String setor, String responsavel) throws Exception {
        return enviar(post("/api/producoes-internas"), tokenNutricionista, """
                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"2026-01-10",
                 "setorOrigem":"%s","responsavelSetor":"%s"}
                """.formatted(produto.getId(), local.getId(), quantidade, setor, responsavel));
    }

    @Test
    void cadastroDeProdutoDeveAceitarOsLimitesDasColunas() throws Exception {
        cadastrarProduto(texto(255), texto(100), texto(20), VALOR_MAXIMO)
                .andExpect(status().isCreated());
    }

    @Test
    void cadastroDeProdutoDeveRecusarCamposAcimaDasColunasCom400() throws Exception {
        cadastrarProduto(texto(256), "Secos", "kg", "1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.nome").value("nome deve ter no máximo 255 caracteres"));
        cadastrarProduto("Produto " + UUID.randomUUID(), texto(101), "kg", "1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.categoria").value("categoria deve ter no máximo 100 caracteres"));
        cadastrarProduto("Produto " + UUID.randomUUID(), "Secos", texto(21), "1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.unidadeMedida").value("unidadeMedida deve ter no máximo 20 caracteres"));
        cadastrarProduto("Produto " + UUID.randomUUID(), "Secos", "kg", VALOR_ACIMA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.valorReferencia")
                        .value("valorReferencia pode ser no máximo 9999999999,99"));
    }

    @Test
    void edicoesDoProdutoDevemRespeitarOsLimites() throws Exception {
        String base = "/api/produtos/" + produto.getId();

        enviar(patch(base + "/unidade-medida"), tokenNutricionista, "{\"unidadeMedida\":\"%s\"}".formatted(texto(20)))
                .andExpect(status().isOk());
        enviar(patch(base + "/unidade-medida"), tokenNutricionista, "{\"unidadeMedida\":\"%s\"}".formatted(texto(21)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.unidadeMedida").exists());

        enviar(patch(base + "/valor-referencia"), tokenNutricionista, "{\"valorReferencia\":" + VALOR_MAXIMO + "}")
                .andExpect(status().isOk());
        enviar(patch(base + "/valor-referencia"), tokenNutricionista, "{\"valorReferencia\":" + VALOR_ACIMA + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.valorReferencia").exists());

        enviar(patch(base + "/quantidade-minima"), tokenNutricionista, "{\"quantidadeMinima\":" + QUANTIDADE_MAXIMA + "}")
                .andExpect(status().isOk());
        enviar(patch(base + "/quantidade-minima"), tokenNutricionista, "{\"quantidadeMinima\":" + QUANTIDADE_ACIMA + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.quantidadeMinima")
                        .value("quantidadeMinima pode ser no máximo 999999999,999"));
    }

    @Test
    void entradaESaidaDevemAceitarOsLimitesDasColunas() throws Exception {
        registrarEntrada(QUANTIDADE_MAXIMA, VALOR_MAXIMO, texto(150))
                .andExpect(status().isCreated());

        enviar(post("/api/movimentacoes/saida"), tokenNutricionista, """
                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"2026-01-11","tipoSaida":"CONSUMO"}
                """.formatted(produto.getId(), local.getId(), QUANTIDADE_MAXIMA))
                .andExpect(status().isCreated());
    }

    @Test
    void entradaESaidaDevemRecusarValoresAcimaDasColunasCom400() throws Exception {
        registrarEntrada(QUANTIDADE_ACIMA, "10", "Fornecedor")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.quantidade").value("quantidade pode ser no máximo 999999999,999"));
        registrarEntrada("1", VALOR_ACIMA, "Fornecedor")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.valor").value("valor pode ser no máximo 9999999999,99"));
        registrarEntrada("1", "10", texto(151))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.fornecedor").value("fornecedor deve ter no máximo 150 caracteres"));

        enviar(post("/api/movimentacoes/saida"), tokenNutricionista, """
                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"2026-01-11","tipoSaida":"CONSUMO"}
                """.formatted(produto.getId(), local.getId(), QUANTIDADE_ACIMA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.quantidade").exists());
    }

    @Test
    void producaoInternaDeveRespeitarOsLimites() throws Exception {
        registrarProducao(QUANTIDADE_MAXIMA, "Setor " + texto(144), texto(150))
                .andExpect(status().isCreated());

        registrarProducao(QUANTIDADE_ACIMA, "Horta", "Responsável")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.quantidade").exists());
        registrarProducao("1", texto(151), "Responsável")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.setorOrigem").value("setorOrigem deve ter no máximo 150 caracteres"));
        registrarProducao("1", "Horta", texto(151))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.responsavelSetor")
                        .value("responsavelSetor deve ter no máximo 150 caracteres"));
    }

    @Test
    void usuarioDeveRespeitarOsLimitesDeNomeEEmail() throws Exception {
        // 255 caracteres: parte local de 64 e domínio de 190, dentro do que o @Email aceita.
        String emailNoLimite = texto(64) + "@" + texto(63) + "." + texto(63) + "." + texto(59) + ".br";
        String emailAcima = texto(64) + "@" + texto(63) + "." + texto(63) + "." + texto(60) + ".br";
        enviar(post("/api/usuarios"), tokenAdmin, """
                {"nome":"%s","email":"%s","perfil":"COZINHA"}
                """.formatted(texto(255), emailNoLimite))
                .andExpect(status().isCreated());

        enviar(post("/api/usuarios"), tokenAdmin, """
                {"nome":"%s","email":"novo-%s@ifpe.edu.br","perfil":"COZINHA"}
                """.formatted(texto(256), UUID.randomUUID()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.nome").value("nome deve ter no máximo 255 caracteres"));
        enviar(post("/api/usuarios"), tokenAdmin, """
                {"nome":"Nome","email":"%s","perfil":"COZINHA"}
                """.formatted(emailAcima))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.email").value("email deve ter no máximo 255 caracteres"));

        Usuario existente = criarUsuario(Perfil.COZINHA);
        enviar(patch("/api/usuarios/" + existente.getId()), tokenAdmin, """
                {"nome":"%s","perfil":"COZINHA"}
                """.formatted(texto(255)))
                .andExpect(status().isOk());
        enviar(patch("/api/usuarios/" + existente.getId()), tokenAdmin, """
                {"nome":"%s","perfil":"COZINHA"}
                """.formatted(texto(256)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.nome").value("nome deve ter no máximo 255 caracteres"));
    }
}
