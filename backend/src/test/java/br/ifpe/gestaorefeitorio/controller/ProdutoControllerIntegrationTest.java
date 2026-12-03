package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.Cardapio;
import br.ifpe.gestaorefeitorio.model.ItemCardapio;
import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.CardapioRepository;
import br.ifpe.gestaorefeitorio.repository.ItemCardapioRepository;
import br.ifpe.gestaorefeitorio.repository.LocalArmazenamentoRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração ponta a ponta do cadastro de produto (US04/#74),
 * cobrindo os critérios de aceite da #75.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class ProdutoControllerIntegrationTest {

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
    private CardapioRepository cardapioRepository;

    @Autowired
    private ItemCardapioRepository itemCardapioRepository;

    @Autowired
    private JwtService jwtService;

    private String tokenPara(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(perfil + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        usuario = usuarioRepository.save(usuario);
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private Produto criarProduto(String nome, String unidadeMedida) {
        return criarProduto(nome, "Secos", unidadeMedida);
    }

    private Produto criarProduto(String nome, String categoria, String unidadeMedida) {
        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setCategoria(categoria);
        produto.setUnidadeMedida(unidadeMedida);
        return produtoRepository.save(produto);
    }

    private LocalArmazenamento criarLocal() {
        LocalArmazenamento local = new LocalArmazenamento();
        local.setNome("Local " + UUID.randomUUID());
        return localArmazenamentoRepository.save(local);
    }

    private void registrarEntrada(UUID produtoId, UUID localId, String quantidade) throws Exception {
        registrarEntrada(produtoId, localId, quantidade, "2026-01-10");
    }

    private void registrarEntrada(UUID produtoId, UUID localId, String quantidade, String data) throws Exception {
        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.NUTRICIONISTA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"%s","origem":"EXTERNA","valor":10.00}
                                """.formatted(produtoId, localId, quantidade, data)))
                .andExpect(status().isCreated());
    }

    private void registrarSaida(String token, UUID produtoId, UUID localId, String quantidade) throws Exception {
        registrarSaida(token, produtoId, localId, quantidade, "2026-01-10");
    }

    private void registrarSaida(String token, UUID produtoId, UUID localId, String quantidade, String data) throws Exception {
        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"%s","tipoSaida":"CONSUMO"}
                                """.formatted(produtoId, localId, quantidade, data)))
                .andExpect(status().isCreated());
    }

    @Test
    void deveRetornar201AoCadastrarProdutoValidoEApareceNaListagem() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/produtos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Arroz","categoria":"Secos","unidadeMedida":"kg","valorReferencia":8.90}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Arroz"))
                .andExpect(jsonPath("$.unidadeMedida").value("kg"));

        mockMvc.perform(get("/api/produtos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Arroz')]").exists());
    }

    // Um produto por nome, sem diferenciar maiúsculas, acentos e espaços (#472).
    private org.springframework.test.web.servlet.ResultActions cadastrarProduto(String token, String nome)
            throws Exception {
        return mockMvc.perform(post("/api/produtos")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"" + nome + "\",\"categoria\":\"Secos\",\"unidadeMedida\":\"kg\"}"));
    }

    @Test
    void deveRetornar409AoCadastrarOMesmoNomeEmOutraGrafia() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        cadastrarProduto(token, "Açúcar Cristal " + sufixo).andExpect(status().isCreated());

        for (String variacao : new String[] { "acucar cristal " + sufixo, " AÇÚCAR   CRISTAL " + sufixo + " ",
                "Açucar Cristal " + sufixo.toUpperCase() }) {
            cadastrarProduto(token, variacao)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.mensagem").value("Já existe um produto com este nome: Açúcar Cristal " + sufixo));
        }
    }

    @Test
    void deveGravarONomeSemEspacosSobrandoEAceitarNomesDiferentes() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        String sufixo = UUID.randomUUID().toString().substring(0, 8);

        cadastrarProduto(token, "  Farinha   de Mandioca " + sufixo + " ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Farinha de Mandioca " + sufixo));
        cadastrarProduto(token, "Farinha de Trigo " + sufixo).andExpect(status().isCreated());
    }

    @Test
    void deveRetornar400SemUnidadeMedida() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/produtos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Arroz","categoria":"Secos","unidadeMedida":""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400SemNomeOuCategoria() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/produtos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"","categoria":"","unidadeMedida":"kg"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400ComValorReferenciaNegativo() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/produtos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Arroz","categoria":"Secos","unidadeMedida":"kg","valorReferencia":-5}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404AoBuscarIdInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/produtos/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveAutorizarConsultaParaQualquerPerfilAutenticado() throws Exception {
        String token = tokenPara(Perfil.COZINHA);

        mockMvc.perform(get("/api/produtos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void deveRetornar401QuandoUsuarioNaoAutenticadoTentaConsultarProdutos() throws Exception {
        mockMvc.perform(get("/api/produtos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRetornar401QuandoUsuarioNaoAutenticadoTentaBuscarProdutoPorId() throws Exception {
        mockMvc.perform(get("/api/produtos/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRetornar403QuandoPerfilNaoNutricionistaTentaCadastrar() throws Exception {
        String token = tokenPara(Perfil.COZINHA);

        mockMvc.perform(post("/api/produtos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Arroz","categoria":"Secos","unidadeMedida":"kg"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar200AoAtualizarUnidadeMedida() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/unidade-medida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"unidadeMedida":"g"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadeMedida").value("g"));

        mockMvc.perform(get("/api/produtos/" + produto.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.unidadeMedida").value("g"));
    }

    @Test
    void deveRetornar400AoAtualizarUnidadeMedidaComValorEmBranco() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/unidade-medida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"unidadeMedida":""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404AoAtualizarUnidadeMedidaDeIdInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(patch("/api/produtos/" + UUID.randomUUID() + "/unidade-medida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"unidadeMedida":"g"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403QuandoPerfilNaoNutricionistaAtualizaUnidadeMedida() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/unidade-medida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"unidadeMedida":"g"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar200AoAtualizarQuantidadeMinima() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/quantidade-minima")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantidadeMinima":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeMinima").value(5));
    }

    @Test
    void deveRetornar400AoAtualizarQuantidadeMinimaNegativa() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/quantidade-minima")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantidadeMinima":-1}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400AoAtualizarQuantidadeMinimaAusente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/quantidade-minima")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404AoAtualizarQuantidadeMinimaDeIdInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(patch("/api/produtos/" + UUID.randomUUID() + "/quantidade-minima")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantidadeMinima":5}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403QuandoPerfilCozinhaAtualizaQuantidadeMinima() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/quantidade-minima")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantidadeMinima":5}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar403QuandoPerfilAdminAtualizaQuantidadeMinima() throws Exception {
        String token = tokenPara(Perfil.ADMIN);
        Produto produto = criarProduto("Arroz", "kg");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/quantidade-minima")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantidadeMinima":5}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar200AoAtualizarControleValidade() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Iogurte", "Frios", "un");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/controle-validade")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"controlaValidade":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.controlaValidade").value(true));
    }

    @Test
    void deveRetornar400AoAtualizarControleValidadeAusente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Iogurte", "Frios", "un");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/controle-validade")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404AoAtualizarControleValidadeDeIdInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(patch("/api/produtos/" + UUID.randomUUID() + "/controle-validade")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"controlaValidade":true}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403QuandoPerfilCozinhaAtualizaControleValidade() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto("Iogurte", "Frios", "un");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/controle-validade")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"controlaValidade":true}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar403QuandoPerfilAdminAtualizaControleValidade() throws Exception {
        String token = tokenPara(Perfil.ADMIN);
        Produto produto = criarProduto("Iogurte", "Frios", "un");

        mockMvc.perform(patch("/api/produtos/" + produto.getId() + "/controle-validade")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"controlaValidade":true}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveFiltrarListagemPorCategoria() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        criarProduto("Leite", "Frios", "L");
        criarProduto("Arroz", "Secos", "kg");

        mockMvc.perform(get("/api/produtos").param("categoria", "Frios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Leite')]").exists())
                .andExpect(jsonPath("$[?(@.nome == 'Arroz')]").doesNotExist());
    }

    @Test
    void deveFiltrarListagemPorCategoriaSemDiferenciarMaiusculas() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        criarProduto("Leite", "Frios", "L");

        mockMvc.perform(get("/api/produtos").param("categoria", "frios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Leite')]").exists());
    }

    @Test
    void deveListarTodosQuandoSemParametroDeCategoria() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        criarProduto("Leite", "Frios", "L");
        criarProduto("Arroz", "Secos", "kg");

        mockMvc.perform(get("/api/produtos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Leite')]").exists())
                .andExpect(jsonPath("$[?(@.nome == 'Arroz')]").exists());
    }

    // Categoria vazia (?categoria=) é tratada como sem filtro.
    @Test
    void deveListarTodosQuandoCategoriaVazia() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        criarProduto("Leite", "Frios", "L");
        criarProduto("Arroz", "Secos", "kg");

        mockMvc.perform(get("/api/produtos").param("categoria", "")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Leite')]").exists())
                .andExpect(jsonPath("$[?(@.nome == 'Arroz')]").exists());
    }

    @Test
    void deveRetornarListaVaziaQuandoCategoriaSemCorrespondencia() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/produtos").param("categoria", "Bebidas")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deveRetornarSaldoTotalCorretoAposEntradasESaidas() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto("Arroz", "Secos", "kg");
        LocalArmazenamento local = criarLocal();

        registrarEntrada(produto.getId(), local.getId(), "10");
        registrarSaida(token, produto.getId(), local.getId(), "4");

        mockMvc.perform(get("/api/produtos/" + produto.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoTotal").value(6));
    }

    @Test
    void deveRetornarSaldoZeroQuandoProdutoSemMovimentacoes() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Feijão", "Secos", "kg");

        mockMvc.perform(get("/api/produtos/" + produto.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoTotal").value(0));
    }

    @Test
    void deveRetornarSaldoPorLocalComLocaisDiferentes() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto("Arroz", "Secos", "kg");
        LocalArmazenamento despensa = criarLocal();
        LocalArmazenamento congelados = criarLocal();

        registrarEntrada(produto.getId(), despensa.getId(), "10");
        registrarEntrada(produto.getId(), congelados.getId(), "5");

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/saldo-por-local")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.localId == '" + despensa.getId() + "')].saldo").value(10.0))
                .andExpect(jsonPath("$[?(@.localId == '" + congelados.getId() + "')].saldo").value(5.0));
    }

    @Test
    void deveRetornarListaVaziaDeSaldoPorLocalQuandoSemMovimentacoes() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Feijão", "Secos", "kg");

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/saldo-por-local")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deveRetornar404AoConsultarSaldoPorLocalDeProdutoInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/produtos/" + UUID.randomUUID() + "/saldo-por-local")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveAutorizarConsultaDeSaldoPorLocalParaQualquerPerfilAutenticado() throws Exception {
        String tokenAdmin = tokenPara(Perfil.ADMIN);
        Produto produto = criarProduto("Feijão", "Secos", "kg");

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/saldo-por-local")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());
    }

    @Test
    void deveRetornarHistoricoOrdenadoDoMaisRecenteParaOMaisAntigo() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto("Arroz", "Secos", "kg");
        LocalArmazenamento local = criarLocal();

        registrarEntrada(produto.getId(), local.getId(), "10", "2026-01-05");
        registrarSaida(token, produto.getId(), local.getId(), "4", "2026-01-10");

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/movimentacoes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].tipo").value("SAIDA"))
                .andExpect(jsonPath("$[0].data").value("2026-01-10"))
                .andExpect(jsonPath("$[0].responsavelEmail").exists())
                .andExpect(jsonPath("$[1].tipo").value("ENTRADA"))
                .andExpect(jsonPath("$[1].data").value("2026-01-05"));
    }

    @Test
    void deveRetornarListaVaziaDeHistoricoQuandoSemMovimentacoes() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Feijão", "Secos", "kg");

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/movimentacoes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deveRetornar404AoConsultarHistoricoDeProdutoInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/produtos/" + UUID.randomUUID() + "/movimentacoes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveAutorizarConsultaDeHistoricoParaQualquerPerfilAutenticado() throws Exception {
        String tokenAdmin = tokenPara(Perfil.ADMIN);
        Produto produto = criarProduto("Feijão", "Secos", "kg");

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/movimentacoes")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());
    }

    @Test
    void deveExibirDataValidadeNoHistoricoQuandoInformada() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Iogurte", "Frios", "un");
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId":"%s","localId":"%s","quantidade":10,"data":"2026-01-10","origem":"EXTERNA","valor":10.00,"dataValidade":"2026-02-10"}
                                """.formatted(produto.getId(), local.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/movimentacoes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].dataValidade").value("2026-02-10"));
    }

    @Test
    void devePermitirNutricionistaExcluirProdutoSemMovimentacoes() throws Exception {
        String tokenNutri = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto("Tempero Especial", "Secos", "kg");

        mockMvc.perform(delete("/api/produtos/" + produto.getId())
                        .header("Authorization", "Bearer " + tokenNutri))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/produtos/" + produto.getId())
                        .header("Authorization", "Bearer " + tokenNutri))
                .andExpect(status().isNotFound());
    }

    @Test
    void naoDevePermitirExcluirProdutoComMovimentacoes() throws Exception {
        String tokenNutri = tokenPara(Perfil.NUTRICIONISTA);
        // Nome único: "Arroz Integral" já existe no catálogo semeado, e o nome agora é único (#472).
        Produto produto = criarProduto("Arroz Integral " + UUID.randomUUID(), "Grãos", "kg");
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + tokenNutri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId":"%s","localId":"%s","quantidade":5,"data":"2026-01-10","origem":"EXTERNA","valor":10.00}
                                """.formatted(produto.getId(), local.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/produtos/" + produto.getId())
                        .header("Authorization", "Bearer " + tokenNutri))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Não é possível excluir o produto porque ele possui movimentações no estoque ou vínculo em cardápio."));
    }

    @Test
    void naoDevePermitirCozinhaExcluirProduto() throws Exception {
        String tokenCozinha = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto("Sal Grosso", "Secos", "kg");

        mockMvc.perform(delete("/api/produtos/" + produto.getId())
                        .header("Authorization", "Bearer " + tokenCozinha))
                .andExpect(status().isForbidden());
    }

    // #573: a listagem calcula saldo e "pode excluir" em lote; o resultado tem de bater com a busca por ID,
    // que continua no cálculo produto a produto.
    @Test
    void deveListarSaldoEPodeExcluirIguaisAosDaBuscaPorId() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        String categoria = "Lote573-" + UUID.randomUUID();
        LocalArmazenamento local = criarLocal();
        Produto comSaldo = criarProduto("Arroz 573", categoria, "kg");
        Produto saldoZerado = criarProduto("Feijão 573", categoria, "kg");
        Produto emCardapio = criarProduto("Leite 573", categoria, "L");
        Produto semUso = criarProduto("Sal 573", categoria, "kg");
        registrarEntrada(comSaldo.getId(), local.getId(), "10");
        registrarSaida(token, comSaldo.getId(), local.getId(), "4");
        registrarEntrada(saldoZerado.getId(), local.getId(), "5");
        registrarSaida(token, saldoZerado.getId(), local.getId(), "5");
        colocarEmCardapio(emCardapio);

        String lista = lerJson(get("/api/produtos").param("categoria", categoria), token);
        String pagina = lerJson(get("/api/produtos").param("categoria", categoria)
                .param("page", "0").param("size", "10"), token);
        assertThat(JsonPath.<Integer>read(pagina, "$.totalElements")).isEqualTo(4);

        Object[][] esperados = {
                {comSaldo, "6", false},
                {saldoZerado, "0", false},
                {emCardapio, "0", false},
                {semUso, "0", true},
        };
        for (Object[] esperado : esperados) {
            Produto produto = (Produto) esperado[0];
            String porId = lerJson(get("/api/produtos/" + produto.getId()), token);
            String filtro = "[?(@.id == '%s')]".formatted(produto.getId());

            for (Object item : List.of(
                    JsonPath.<List<Object>>read(lista, "$" + filtro).get(0),
                    JsonPath.<List<Object>>read(pagina, "$.content" + filtro).get(0),
                    JsonPath.read(porId, "$"))) {
                Map<?, ?> dto = (Map<?, ?>) item;
                assertThat(new BigDecimal(dto.get("saldoTotal").toString()))
                        .as("saldo de %s", produto.getNome()).isEqualByComparingTo((String) esperado[1]);
                assertThat(dto.get("podeExcluir")).as("podeExcluir de %s", produto.getNome()).isEqualTo(esperado[2]);
            }
        }
    }

    private String lerJson(MockHttpServletRequestBuilder requisicao, String token) throws Exception {
        return mockMvc.perform(requisicao.header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private void colocarEmCardapio(Produto produto) {
        Cardapio cardapio = new Cardapio();
        cardapio.setRefeicao("Almoço");
        cardapio.setData(LocalDate.of(2026, 1, 12));
        cardapio.setPessoasEstimadas(100);
        cardapio = cardapioRepository.save(cardapio);
        ItemCardapio item = new ItemCardapio();
        item.setCardapio(cardapio);
        item.setProduto(produto);
        item.setQuantidadePorPessoa(new BigDecimal("0.200"));
        itemCardapioRepository.save(item);
    }
}
