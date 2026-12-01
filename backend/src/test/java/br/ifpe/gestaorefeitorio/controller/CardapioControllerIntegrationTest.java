package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.CardapioRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração ponta a ponta do cadastro de cardápio com projeção de
 * consumo (US17/#154, critérios de aceite da #155) e da projeção de consumo
 * por período (US18/#157, critérios de aceite da #158).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class CardapioControllerIntegrationTest {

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
    private CardapioRepository cardapioRepository;

    @Autowired
    private JwtService jwtService;

    private Usuario criarUsuario(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(perfil + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    private String tokenPara(Perfil perfil) {
        Usuario usuario = criarUsuario(perfil);
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private Produto criarProduto() {
        Produto produto = new Produto();
        produto.setNome("Arroz " + UUID.randomUUID());
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        return produtoRepository.save(produto);
    }

    private String corpoValido(UUID produtoId) {
        return corpoComData(produtoId, "2026-01-10", "0.200", 50);
    }

    private String corpoComData(UUID produtoId, String data, String quantidadePorPessoa, int pessoasEstimadas) {
        return """
                {"refeicao":"Almoço","data":"%s","pessoasEstimadas":%d,
                 "itens":[{"produtoId":"%s","quantidadePorPessoa":%s}]}
                """.formatted(data, pessoasEstimadas, produtoId, quantidadePorPessoa);
    }

    private void registrarCardapio(String token, UUID produtoId, String data, String quantidadePorPessoa,
            int pessoasEstimadas) throws Exception {
        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoComData(produtoId, data, quantidadePorPessoa, pessoasEstimadas)))
                .andExpect(status().isCreated());
    }

    @Test
    void deveRegistrarCardapioComSucesso() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.refeicao").value("Almoço"))
                .andExpect(jsonPath("$.pessoasEstimadas").value(50))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].produtoId").value(produto.getId().toString()))
                .andExpect(jsonPath("$.itens[0].projecaoConsumo").value(10.0));
    }

    @Test
    void deveRetornar400QuandoItensVazio() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refeicao":"Almoço","data":"2026-01-10","pessoasEstimadas":50,"itens":[]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoCamposObrigatoriosAusentes() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404ENaoPersistirQuandoItemComProdutoInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(UUID.randomUUID())))
                .andExpect(status().isNotFound());

        assertThat(cardapioRepository.findAll()).isEmpty();
    }

    @Test
    void deveRetornar403QuandoPerfilCozinha() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto();

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar403QuandoPerfilAdmin() throws Exception {
        String token = tokenPara(Perfil.ADMIN);
        Produto produto = criarProduto();

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveAutorizarConsultaParaQualquerPerfilAutenticado() throws Exception {
        String tokenNutricionista = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + tokenNutricionista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId())))
                .andExpect(status().isCreated());

        String tokenCozinha = tokenPara(Perfil.COZINHA);
        mockMvc.perform(get("/api/cardapios")
                        .header("Authorization", "Bearer " + tokenCozinha))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void deveRetornar404AoConsultarCardapioInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/cardapios/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveSomarProjecaoDeVariosCardapiosNoPeriodo() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();

        registrarCardapio(token, produto.getId(), "2026-01-05", "0.200", 50); // 10.000
        registrarCardapio(token, produto.getId(), "2026-01-15", "0.100", 40); // 4.000

        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-01-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].produtoId").value(produto.getId().toString()))
                .andExpect(jsonPath("$[0].quantidadeEstimada").value(14.0));
    }

    @Test
    void deveExcluirCardapiosForaDoPeriodoInformado() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();

        registrarCardapio(token, produto.getId(), "2025-12-20", "0.200", 50); // antes do período
        registrarCardapio(token, produto.getId(), "2026-01-15", "0.100", 40); // dentro do período
        registrarCardapio(token, produto.getId(), "2026-02-05", "0.300", 30); // depois do período

        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-01-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].quantidadeEstimada").value(4.0));
    }

    @Test
    void deveRetornarListaVaziaQuandoSemCardapioNoPeriodoInformado() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-01-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    // Mesmo limite de período dos relatórios (#478).
    @Test
    void deveRecusarProjecaoComPeriodoAcimaDe366Dias() throws Exception {
        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2025-01-01")
                        .param("dataFim", "2026-01-02")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.NUTRICIONISTA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O período pode ter no máximo 366 dias"));
    }

    @Test
    void deveRetornar400QuandoDataFimAnteriorADataInicioNaProjecao() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2026-01-31")
                        .param("dataFim", "2026-01-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoParametrosDePeriodoAusentes() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveAutorizarConsultaDeProjecaoParaQualquerPerfilAutenticado() throws Exception {
        String token = tokenPara(Perfil.COZINHA);

        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2026-01-01")
                        .param("dataFim", "2026-01-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    // Unicidade e correção do cardápio (#476).
    private String corpo(String refeicao, String data, int pessoas, UUID... produtos) {
        StringBuilder itens = new StringBuilder();
        for (UUID produto : produtos) {
            if (itens.length() > 0) {
                itens.append(',');
            }
            itens.append("{\"produtoId\":\"").append(produto).append("\",\"quantidadePorPessoa\":0.100}");
        }
        return """
                {"refeicao":"%s","data":"%s","pessoasEstimadas":%d,"itens":[%s]}
                """.formatted(refeicao, data, pessoas, itens);
    }

    private String cadastrar(String token, String corpo) throws Exception {
        String resposta = mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(resposta, "$.id");
    }

    @Test
    void deveRetornar409AoCadastrarSegundoCardapioNaMesmaDataERefeicao() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        cadastrar(token, corpo("Almoço", "2026-03-02", 30, produto.getId()));

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("  ALMOÇO ", "2026-03-02", 40, produto.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value(
                        "Já existe cardápio de ALMOÇO para 2026-03-02. Edite o cardápio existente."));

        assertThat(cardapioRepository.findAll()).hasSize(1);
    }

    @Test
    void devePermitirMesmaRefeicaoEmOutraDataEOutraRefeicaoNaMesmaData() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        cadastrar(token, corpo("Almoço", "2026-03-02", 30, produto.getId()));

        cadastrar(token, corpo("Almoço", "2026-03-03", 30, produto.getId()));
        cadastrar(token, corpo("Jantar", "2026-03-02", 30, produto.getId()));

        assertThat(cardapioRepository.findAll()).hasSize(3);
    }

    @Test
    void deveRetornar400ENaoPersistirQuandoProdutoRepetidoNoCardapio() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();

        mockMvc.perform(post("/api/cardapios")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Almoço", "2026-03-02", 30, produto.getId(), produto.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "itens não pode repetir o mesmo produto: informe a quantidade por pessoa uma vez só"));

        assertThat(cardapioRepository.findAll()).isEmpty();
    }

    @Test
    void deveEditarCardapioSubstituindoItensERecalcularAProjecao() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto arroz = criarProduto();
        Produto feijao = criarProduto();
        String id = cadastrar(token, corpo("Almoço", "2026-03-02", 30, arroz.getId()));

        mockMvc.perform(put("/api/cardapios/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Almoço", "2026-03-02", 50, feijao.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.pessoasEstimadas").value(50))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].produtoId").value(feijao.getId().toString()))
                .andExpect(jsonPath("$.itens[0].projecaoConsumo").value(5.0));

        // Só o cardápio editado entra na projeção, sem somar a versão anterior.
        mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2026-03-01")
                        .param("dataFim", "2026-03-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].produtoId").value(feijao.getId().toString()))
                .andExpect(jsonPath("$[0].quantidadeEstimada").value(5.0));
    }

    @Test
    void devePermitirEditarMantendoOsMesmosProdutosEAMesmaDataERefeicao() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto arroz = criarProduto();
        Produto feijao = criarProduto();
        String id = cadastrar(token, corpo("Almoço", "2026-03-02", 30, arroz.getId(), feijao.getId()));

        mockMvc.perform(put("/api/cardapios/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("almoço", "2026-03-02", 35, feijao.getId(), arroz.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens.length()").value(2));
    }

    @Test
    void deveRetornar409AoEditarParaDataERefeicaoDeOutroCardapio() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        cadastrar(token, corpo("Almoço", "2026-03-02", 30, produto.getId()));
        String jantar = cadastrar(token, corpo("Jantar", "2026-03-02", 30, produto.getId()));

        mockMvc.perform(put("/api/cardapios/" + jantar)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Almoço", "2026-03-02", 30, produto.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void deveExcluirCardapioERetornar404Depois() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        String id = cadastrar(token, corpo("Almoço", "2026-03-02", 30, produto.getId()));

        mockMvc.perform(delete("/api/cardapios/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/cardapios/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        // Depois de excluir, a mesma data e refeição pode ser cadastrada de novo.
        cadastrar(token, corpo("Almoço", "2026-03-02", 30, produto.getId()));
    }

    @Test
    void deveRetornar404AoEditarOuExcluirCardapioInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        UUID inexistente = UUID.randomUUID();

        mockMvc.perform(put("/api/cardapios/" + inexistente)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Almoço", "2026-03-02", 30, produto.getId())))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/cardapios/" + inexistente)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403AoEditarOuExcluirComPerfilNaoNutricionista() throws Exception {
        Produto produto = criarProduto();
        String id = cadastrar(tokenPara(Perfil.NUTRICIONISTA), corpo("Almoço", "2026-03-02", 30, produto.getId()));

        for (Perfil perfil : new Perfil[] { Perfil.COZINHA, Perfil.ADMIN }) {
            String token = tokenPara(perfil);
            mockMvc.perform(put("/api/cardapios/" + id)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpo("Almoço", "2026-03-02", 99, produto.getId())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/cardapios/" + id)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        assertThat(cardapioRepository.findById(UUID.fromString(id))).get()
                .extracting(c -> c.getPessoasEstimadas()).isEqualTo(30);
    }

    // Limites de grandeza iguais aos do front e projeção com escala fixa (#477).
    private String corpoComQuantidade(String refeicao, int pessoas, UUID produto, String quantidade) {
        return """
                {"refeicao":"%s","data":"2026-04-06","pessoasEstimadas":%d,
                 "itens":[{"produtoId":"%s","quantidadePorPessoa":%s}]}
                """.formatted(refeicao, pessoas, produto, quantidade);
    }

    private ResultActions postar(String token, String corpo) throws Exception {
        return mockMvc.perform(post("/api/cardapios")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    @Test
    void deveRecusarGrandezasForaDosLimitesCom400() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        UUID produto = criarProduto().getId();

        postar(token, corpoComQuantidade("Almoço", 0, produto, "0.100")).andExpect(status().isBadRequest());
        postar(token, corpoComQuantidade("Almoço", 10001, produto, "0.100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.pessoasEstimadas").value("pessoasEstimadas pode ser no máximo 10000"));
        for (String quantidade : new String[] { "0", "0.0005", "100.001", "1.2345" }) {
            postar(token, corpoComQuantidade("Almoço", 30, produto, quantidade)).andExpect(status().isBadRequest());
        }
        postar(token, corpoComQuantidade("x".repeat(101), 30, produto, "0.100")).andExpect(status().isBadRequest());

        StringBuilder itens = new StringBuilder();
        for (int i = 0; i < 101; i++) {
            itens.append(i == 0 ? "" : ",")
                    .append("{\"produtoId\":\"").append(UUID.randomUUID()).append("\",\"quantidadePorPessoa\":0.1}");
        }
        postar(token, "{\"refeicao\":\"Almoço\",\"data\":\"2026-04-06\",\"pessoasEstimadas\":30,\"itens\":["
                + itens + "]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.itens").value("itens pode ter no máximo 100 produtos"));

        assertThat(cardapioRepository.findAll()).isEmpty();
    }

    @Test
    void deveAceitarOsValoresNosLimitesExatos() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        UUID produto = criarProduto().getId();

        postar(token, corpoComQuantidade("Café", 1, produto, "0.001")).andExpect(status().isCreated());
        postar(token, corpoComQuantidade("Almoço", 10000, produto, "100"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itens[0].projecaoConsumo").value(1000000.0));
    }

    @Test
    void projecaoDeveSerExataEComTresCasas() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        UUID produto = criarProduto().getId();

        String resposta = postar(token, corpoComQuantidade("Jantar", 3, produto, "0.333"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        // 0,333 × 3 = 0,999 exato (em double daria 0.9990000000000001), sempre com 3 casas.
        assertThat(resposta).contains("\"projecaoConsumo\":0.999");

        String periodo = mockMvc.perform(get("/api/cardapios/projecao-consumo")
                        .param("dataInicio", "2026-04-01")
                        .param("dataFim", "2026-04-30")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(periodo).contains("\"quantidadeEstimada\":0.999");

        String inteiro = postar(token, corpoComQuantidade("Almoço", 50, produto, "0.2"))
                .andReturn().getResponse().getContentAsString();
        assertThat(inteiro).contains("\"projecaoConsumo\":10.000");
    }
}
