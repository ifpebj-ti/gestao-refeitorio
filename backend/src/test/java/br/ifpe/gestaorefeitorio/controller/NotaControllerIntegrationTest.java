package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.Nota;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Remetente;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.OrigemMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.StatusNota;
import br.ifpe.gestaorefeitorio.model.enums.TipoMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.TipoSaida;
import br.ifpe.gestaorefeitorio.repository.LocalArmazenamentoRepository;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoRepository;
import br.ifpe.gestaorefeitorio.repository.NotaRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import br.ifpe.gestaorefeitorio.repository.RemetenteRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração ponta a ponta do registro de nota de recebimento (US27/#287), cobrindo
 * os critérios de aceite: nota PENDENTE com as entradas vinculadas, número único por remetente,
 * validação de remetente e movimentações, e restrição ao perfil NUTRICIONISTA.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class NotaControllerIntegrationTest {

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RemetenteRepository remetenteRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private LocalArmazenamentoRepository localArmazenamentoRepository;

    @Autowired
    private MovimentacaoRepository movimentacaoRepository;

    @Autowired
    private NotaRepository notaRepository;

    @Autowired
    private JwtService jwtService;

    private Usuario nutricionista;
    private String tokenNutricionista;
    private Remetente remetente;

    @BeforeEach
    void setUp() {
        nutricionista = criarUsuario(Perfil.NUTRICIONISTA);
        tokenNutricionista = tokenPara(nutricionista);
        remetente = criarRemetente("Agroindústria", true);
    }

    private Usuario criarUsuario(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    private String tokenPara(Usuario usuario) {
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private Remetente criarRemetente(String nome, boolean ativo) {
        Remetente novo = new Remetente();
        novo.setNome(nome + " " + UUID.randomUUID());
        novo.setAtivo(ativo);
        return remetenteRepository.save(novo);
    }

    private Movimentacao criarMovimentacao(TipoMovimentacao tipo) {
        Produto produto = new Produto();
        produto.setNome("Feijão " + UUID.randomUUID());
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        produto = produtoRepository.save(produto);

        LocalArmazenamento local = new LocalArmazenamento();
        local.setNome("Despensa " + UUID.randomUUID());
        local = localArmazenamentoRepository.save(local);

        Movimentacao movimentacao = new Movimentacao();
        movimentacao.setProduto(produto);
        movimentacao.setLocal(local);
        movimentacao.setTipo(tipo);
        movimentacao.setQuantidade(new BigDecimal("10"));
        movimentacao.setData(LocalDate.now());
        movimentacao.setResponsavel(nutricionista);
        if (tipo == TipoMovimentacao.ENTRADA) {
            movimentacao.setOrigem(OrigemMovimentacao.EXTERNA);
            movimentacao.setValor(new BigDecimal("50.00"));
            movimentacao.setLote("L-2026-01");
            movimentacao.setDataValidade(LocalDate.now().plusMonths(6));
        } else {
            movimentacao.setTipoSaida(TipoSaida.CONSUMO);
        }
        return movimentacaoRepository.save(movimentacao);
    }

    private String corpo(String numero, String data, UUID remetenteId, List<UUID> movimentacaoIds) {
        String ids = movimentacaoIds.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(","));
        return """
                {"numero":"%s","data":"%s","remetenteId":"%s","movimentacaoIds":[%s],"observacoes":"Entrega parcial"}
                """.formatted(numero, data, remetenteId, ids);
    }

    private String corpo(String numero, UUID remetenteId, List<UUID> movimentacaoIds) {
        return corpo(numero, LocalDate.now().toString(), remetenteId, movimentacaoIds);
    }

    private ResultActions registrar(String token, String corpo) throws Exception {
        return mockMvc.perform(post("/api/notas")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    @Test
    void deveRetornar201ComNotaPendenteEEntradasVinculadas() throws Exception {
        Movimentacao entrada1 = criarMovimentacao(TipoMovimentacao.ENTRADA);
        Movimentacao entrada2 = criarMovimentacao(TipoMovimentacao.ENTRADA);

        registrar(tokenNutricionista, corpo(" NF-100 ", remetente.getId(), List.of(entrada1.getId(), entrada2.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.numero").value("NF-100"))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.observacoes").value("Entrega parcial"))
                .andExpect(jsonPath("$.possuiDocumento").value(false))
                .andExpect(jsonPath("$.remetente.id").value(remetente.getId().toString()))
                .andExpect(jsonPath("$.remetente.nome").value(remetente.getNome()))
                .andExpect(jsonPath("$.registradoPor.email").value(nutricionista.getEmail()))
                .andExpect(jsonPath("$.entradas.length()").value(2))
                .andExpect(jsonPath("$.entradas[0].movimentacaoId").value(entrada1.getId().toString()))
                .andExpect(jsonPath("$.entradas[0].produtoNome").value(entrada1.getProduto().getNome()))
                .andExpect(jsonPath("$.entradas[0].quantidade").value(10))
                .andExpect(jsonPath("$.entradas[0].unidadeMedida").value("kg"))
                .andExpect(jsonPath("$.entradas[0].localNome").value(entrada1.getLocal().getNome()))
                .andExpect(jsonPath("$.entradas[0].lote").value("L-2026-01"))
                .andExpect(jsonPath("$.entradas[0].dataValidade").value(entrada1.getDataValidade().toString()))
                .andExpect(jsonPath("$.entradas[0].data").value(entrada1.getData().toString()));
    }

    @Test
    void deveRetornar409QuandoNumeroJaUsadoPeloMesmoRemetente() throws Exception {
        registrar(tokenNutricionista, corpo("NF-200", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isCreated());

        registrar(tokenNutricionista, corpo("NF-200", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void devePermitirMesmoNumeroParaRemetentesDiferentes() throws Exception {
        Remetente outro = criarRemetente("Cooperativa", true);

        registrar(tokenNutricionista, corpo("NF-300", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isCreated());

        registrar(tokenNutricionista, corpo("NF-300", outro.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isCreated());
    }

    @Test
    void deveRetornar404QuandoRemetenteInexistente() throws Exception {
        registrar(tokenNutricionista, corpo("NF-1", UUID.randomUUID(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar409QuandoRemetenteInativo() throws Exception {
        Remetente inativo = criarRemetente("Inativo", false);

        registrar(tokenNutricionista, corpo("NF-1", inativo.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void deveRetornar404QuandoMovimentacaoInexistente() throws Exception {
        registrar(tokenNutricionista, corpo("NF-1", remetente.getId(), List.of(UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar400QuandoMovimentacaoDeSaida() throws Exception {
        registrar(tokenNutricionista, corpo("NF-1", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.SAIDA).getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar409QuandoEntradaJaVinculadaAOutraNota() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);

        registrar(tokenNutricionista, corpo("NF-400", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isCreated());

        registrar(tokenNutricionista, corpo("NF-401", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void deveRetornar400QuandoListaDeMovimentacoesVazia() throws Exception {
        registrar(tokenNutricionista, corpo("NF-1", remetente.getId(), List.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.movimentacaoIds").exists());
    }

    @Test
    void deveRetornar400QuandoMovimentacoesRepetidas() throws Exception {
        UUID id = criarMovimentacao(TipoMovimentacao.ENTRADA).getId();

        registrar(tokenNutricionista, corpo("NF-1", remetente.getId(), List.of(id, id)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoDataNoFuturo() throws Exception {
        registrar(tokenNutricionista, corpo("NF-1", LocalDate.now().plusDays(2).toString(), remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.data").exists());
    }

    @Test
    void deveRetornar400QuandoNumeroEmBranco() throws Exception {
        registrar(tokenNutricionista, corpo("  ", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.numero").exists());
    }

    @ParameterizedTest
    @EnumSource(value = Perfil.class, names = { "COZINHA", "ADMIN" })
    void deveRetornar403ParaPerfilSemPermissao(Perfil perfil) throws Exception {
        registrar(tokenPara(criarUsuario(perfil)), corpo("NF-1", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar401SemToken() throws Exception {
        mockMvc.perform(post("/api/notas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("NF-1", remetente.getId(), List.of(UUID.randomUUID()))))
                .andExpect(status().isUnauthorized());
    }

    // ---- GET /api/notas/entradas-disponiveis (#288) ----

    private Produto criarProduto() {
        Produto produto = new Produto();
        produto.setNome("Macarrão " + UUID.randomUUID());
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("pct");
        return produtoRepository.save(produto);
    }

    private Movimentacao criarEntrada(Produto produto, LocalDate data, String fornecedor) {
        LocalArmazenamento local = new LocalArmazenamento();
        local.setNome("Despensa " + UUID.randomUUID());
        local = localArmazenamentoRepository.save(local);

        Movimentacao entrada = new Movimentacao();
        entrada.setProduto(produto);
        entrada.setLocal(local);
        entrada.setTipo(TipoMovimentacao.ENTRADA);
        entrada.setOrigem(OrigemMovimentacao.EXTERNA);
        entrada.setQuantidade(new BigDecimal("5"));
        entrada.setValor(new BigDecimal("20.00"));
        entrada.setData(data);
        entrada.setFornecedor(fornecedor);
        entrada.setLote("L-77");
        entrada.setDataValidade(data.plusMonths(3));
        entrada.setResponsavel(nutricionista);
        return movimentacaoRepository.save(entrada);
    }

    private void vincularANota(Movimentacao entrada, StatusNota status) {
        Nota nota = new Nota();
        nota.setNumero("NF-" + UUID.randomUUID().toString().substring(0, 8));
        nota.setData(LocalDate.now());
        nota.setRemetente(remetente);
        nota.setRegistradoPor(nutricionista);
        nota.setStatus(status);
        nota.substituirMovimentacoes(List.of(entrada));
        notaRepository.save(nota);
    }

    private ResultActions listar(String token, String query) throws Exception {
        return mockMvc.perform(get("/api/notas/entradas-disponiveis" + query)
                .header("Authorization", "Bearer " + token));
    }

    @Test
    void deveListarSoEntradasSemNotaComTodosOsCampos() throws Exception {
        Produto produto = criarProduto();
        Movimentacao livre = criarEntrada(produto, LocalDate.now().minusDays(1), "Cooperativa Agro");
        Movimentacao pendente = criarEntrada(produto, LocalDate.now().minusDays(1), null);
        Movimentacao cancelada = criarEntrada(produto, LocalDate.now().minusDays(1), null);
        vincularANota(pendente, StatusNota.PENDENTE);
        vincularANota(cancelada, StatusNota.CANCELADA);
        Movimentacao saida = criarMovimentacao(TipoMovimentacao.SAIDA);

        listar(tokenNutricionista, "?produtoId=" + produto.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].movimentacaoId").value(livre.getId().toString()))
                .andExpect(jsonPath("$[0].produtoId").value(produto.getId().toString()))
                .andExpect(jsonPath("$[0].produtoNome").value(produto.getNome()))
                .andExpect(jsonPath("$[0].unidadeMedida").value("pct"))
                .andExpect(jsonPath("$[0].quantidade").value(5))
                .andExpect(jsonPath("$[0].localNome").value(livre.getLocal().getNome()))
                .andExpect(jsonPath("$[0].data").value(livre.getData().toString()))
                .andExpect(jsonPath("$[0].lote").value("L-77"))
                .andExpect(jsonPath("$[0].dataValidade").value(livre.getDataValidade().toString()))
                .andExpect(jsonPath("$[0].fornecedor").value("Cooperativa Agro"));

        listar(tokenNutricionista, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].movimentacaoId").value(hasItem(livre.getId().toString())))
                .andExpect(jsonPath("$[*].movimentacaoId").value(not(hasItem(pendente.getId().toString()))))
                .andExpect(jsonPath("$[*].movimentacaoId").value(not(hasItem(cancelada.getId().toString()))))
                .andExpect(jsonPath("$[*].movimentacaoId").value(not(hasItem(saida.getId().toString()))));
    }

    @Test
    void deveDeixarDeListarEntradaDepoisDeRegistrarNotaPelaApi() throws Exception {
        Produto produto = criarProduto();
        Movimentacao entrada = criarEntrada(produto, LocalDate.now(), null);

        registrar(tokenNutricionista, corpo("NF-500", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isCreated());

        listar(tokenNutricionista, "?produtoId=" + produto.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deveOrdenarDaDataMaisRecenteParaAMaisAntiga() throws Exception {
        Produto produto = criarProduto();
        LocalDate hoje = LocalDate.now();
        Movimentacao antiga = criarEntrada(produto, hoje.minusDays(5), null);
        Movimentacao recente = criarEntrada(produto, hoje.minusDays(1), null);
        Movimentacao meio = criarEntrada(produto, hoje.minusDays(3), null);

        listar(tokenNutricionista, "?produtoId=" + produto.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].movimentacaoId").value(recente.getId().toString()))
                .andExpect(jsonPath("$[1].movimentacaoId").value(meio.getId().toString()))
                .andExpect(jsonPath("$[2].movimentacaoId").value(antiga.getId().toString()));
    }

    @Test
    void deveFiltrarPorPeriodoIncluindoAsDuasPontas() throws Exception {
        Produto produto = criarProduto();
        criarEntrada(produto, LocalDate.of(2026, 1, 9), null);
        Movimentacao inicio = criarEntrada(produto, LocalDate.of(2026, 1, 10), null);
        Movimentacao fim = criarEntrada(produto, LocalDate.of(2026, 1, 20), null);
        criarEntrada(produto, LocalDate.of(2026, 1, 21), null);

        listar(tokenNutricionista, "?produtoId=" + produto.getId() + "&dataInicio=2026-01-10&dataFim=2026-01-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].movimentacaoId").value(fim.getId().toString()))
                .andExpect(jsonPath("$[1].movimentacaoId").value(inicio.getId().toString()));

        listar(tokenNutricionista, "?produtoId=" + produto.getId() + "&dataInicio=2026-01-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void deveFiltrarPorFornecedorParcialSemDiferenciarCaixa() throws Exception {
        Produto produto = criarProduto();
        Movimentacao agro = criarEntrada(produto, LocalDate.now(), "Cooperativa AGROINDUSTRIA Belo Jardim");
        criarEntrada(produto, LocalDate.now(), "Mercado Central");
        criarEntrada(produto, LocalDate.now(), null);

        listar(tokenNutricionista, "?produtoId=" + produto.getId() + "&fornecedor=agroindustria")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].movimentacaoId").value(agro.getId().toString()));
    }

    @Test
    void deveTratarCuringaDoLikeComoTextoNoFiltroDeFornecedor() throws Exception {
        Produto produto = criarProduto();
        criarEntrada(produto, LocalDate.now(), "Mercado Central");
        Movimentacao comPercentual = criarEntrada(produto, LocalDate.now(), "Desconto 100% Ltda");

        mockMvc.perform(get("/api/notas/entradas-disponiveis")
                        .param("produtoId", produto.getId().toString())
                        .param("fornecedor", "%")
                        .header("Authorization", "Bearer " + tokenNutricionista))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].movimentacaoId").value(comPercentual.getId().toString()));
    }

    @Test
    void deveAplicarFiltrosCombinadosComELogico() throws Exception {
        Produto produto = criarProduto();
        Produto outroProduto = criarProduto();
        Movimentacao alvo = criarEntrada(produto, LocalDate.of(2026, 3, 10), "Feira Livre");
        criarEntrada(produto, LocalDate.of(2026, 2, 10), "Feira Livre");
        criarEntrada(produto, LocalDate.of(2026, 3, 10), "Mercado Central");
        criarEntrada(outroProduto, LocalDate.of(2026, 3, 10), "Feira Livre");

        listar(tokenNutricionista, "?produtoId=" + produto.getId()
                + "&fornecedor=feira&dataInicio=2026-03-01&dataFim=2026-03-31")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].movimentacaoId").value(alvo.getId().toString()));
    }

    @Test
    void deveRetornar400QuandoDataInicioDepoisDeDataFim() throws Exception {
        listar(tokenNutricionista, "?dataInicio=2026-02-01&dataFim=2026-01-01")
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoProdutoIdOuDataEmFormatoInvalido() throws Exception {
        listar(tokenNutricionista, "?produtoId=abc").andExpect(status().isBadRequest());
        listar(tokenNutricionista, "?dataInicio=10-01-2026").andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @EnumSource(value = Perfil.class, names = { "COZINHA", "ADMIN" })
    void deveRetornar403AoListarEntradasComPerfilSemPermissao(Perfil perfil) throws Exception {
        listar(tokenPara(criarUsuario(perfil)), "").andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar401AoListarEntradasSemToken() throws Exception {
        mockMvc.perform(get("/api/notas/entradas-disponiveis"))
                .andExpect(status().isUnauthorized());
    }

    // ---- PUT /api/notas/{id} (#289) ----

    private String registrarERetornarJson(String numero, List<UUID> movimentacaoIds) throws Exception {
        return registrar(tokenNutricionista, corpo(numero, remetente.getId(), movimentacaoIds))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private UUID registrarNota(String numero, List<UUID> movimentacaoIds) throws Exception {
        return UUID.fromString(JsonPath.read(registrarERetornarJson(numero, movimentacaoIds), "$.id"));
    }

    private ResultActions editar(String token, UUID notaId, String corpo) throws Exception {
        return mockMvc.perform(put("/api/notas/" + notaId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    @Test
    void deveEditarNotaPendenteSubstituindoEntradasSemMudarRegistradoPorNemCriadoEm() throws Exception {
        Produto produto = criarProduto();
        Movimentacao mantida = criarEntrada(produto, LocalDate.now(), null);
        Movimentacao retirada = criarEntrada(produto, LocalDate.now(), null);
        Movimentacao nova = criarEntrada(produto, LocalDate.now(), null);
        String registrada = registrarERetornarJson("NF-600", List.of(mantida.getId(), retirada.getId()));
        UUID notaId = UUID.fromString(JsonPath.read(registrada, "$.id"));
        String criadoEm = JsonPath.read(registrada, "$.criadoEm");

        Remetente outro = criarRemetente("Cooperativa", true);
        // Outra nutricionista edita: registradoPor continua sendo quem registrou.
        String tokenOutraNutri = tokenPara(criarUsuario(Perfil.NUTRICIONISTA));

        editar(tokenOutraNutri, notaId, """
                {"numero":" NF-601 ","data":"%s","remetenteId":"%s","movimentacaoIds":["%s","%s"],"observacoes":"Corrigida"}
                """.formatted(LocalDate.now().minusDays(1), outro.getId(), mantida.getId(), nova.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notaId.toString()))
                .andExpect(jsonPath("$.numero").value("NF-601"))
                .andExpect(jsonPath("$.data").value(LocalDate.now().minusDays(1).toString()))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.observacoes").value("Corrigida"))
                .andExpect(jsonPath("$.remetente.id").value(outro.getId().toString()))
                .andExpect(jsonPath("$.registradoPor.email").value(nutricionista.getEmail()))
                .andExpect(jsonPath("$.criadoEm").value(criadoEm))
                .andExpect(jsonPath("$.entradas.length()").value(2))
                .andExpect(jsonPath("$.entradas[*].movimentacaoId").value(hasItem(mantida.getId().toString())))
                .andExpect(jsonPath("$.entradas[*].movimentacaoId").value(hasItem(nova.getId().toString())));

        // A entrada retirada volta a ficar disponível (#288); a mantida e a nova, não.
        listar(tokenNutricionista, "?produtoId=" + produto.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].movimentacaoId").value(retirada.getId().toString()));
    }

    @Test
    void deveManterOProprioNumeroSemConflito() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-610", List.of(entrada.getId()));

        editar(tokenNutricionista, notaId, corpo("NF-610", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("NF-610"));
    }

    @Test
    void deveRetornar409AoEditarParaNumeroDeOutraNotaDoMesmoRemetente() throws Exception {
        registrarNota("NF-620", List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId()));
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-621", List.of(entrada.getId()));

        editar(tokenNutricionista, notaId, corpo("NF-620", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void deveRetornar409AoEditarComEntradaVinculadaAOutraNota() throws Exception {
        Movimentacao deOutra = criarMovimentacao(TipoMovimentacao.ENTRADA);
        registrarNota("NF-630", List.of(deOutra.getId()));
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-631", List.of(entrada.getId()));

        editar(tokenNutricionista, notaId, corpo("NF-631", remetente.getId(),
                List.of(entrada.getId(), deOutra.getId())))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @EnumSource(value = StatusNota.class, names = { "VALIDADA", "CANCELADA" })
    void deveRetornar409AoEditarNotaQueNaoEstaPendente(StatusNota status) throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-640", List.of(entrada.getId()));
        Nota nota = notaRepository.findById(notaId).orElseThrow();
        nota.setStatus(status);
        notaRepository.save(nota);

        editar(tokenNutricionista, notaId, corpo("NF-641", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void deveRetornar404AoEditarNotaInexistente() throws Exception {
        editar(tokenNutricionista, UUID.randomUUID(), corpo("NF-1", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void devePermitirManterRemetenteInativadoDepoisDoRegistro() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-650", List.of(entrada.getId()));
        remetente.setAtivo(false);
        remetenteRepository.save(remetente);

        editar(tokenNutricionista, notaId, corpo("NF-650", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isOk());
    }

    @Test
    void deveRetornar409AoTrocarParaRemetenteInativo() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-660", List.of(entrada.getId()));
        Remetente inativo = criarRemetente("Inativo", false);

        editar(tokenNutricionista, notaId, corpo("NF-660", inativo.getId(), List.of(entrada.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void deveManterValidacoesDoRegistroNaEdicao() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-670", List.of(entrada.getId()));

        editar(tokenNutricionista, notaId, corpo("NF-670", remetente.getId(),
                List.of(criarMovimentacao(TipoMovimentacao.SAIDA).getId())))
                .andExpect(status().isBadRequest());
        editar(tokenNutricionista, notaId, corpo("NF-670", remetente.getId(), List.of()))
                .andExpect(status().isBadRequest());
        editar(tokenNutricionista, notaId, corpo("NF-670", remetente.getId(), List.of(entrada.getId(), entrada.getId())))
                .andExpect(status().isBadRequest());
        editar(tokenNutricionista, notaId, corpo("NF-670", LocalDate.now().plusDays(2).toString(),
                remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @EnumSource(value = Perfil.class, names = { "COZINHA", "ADMIN" })
    void deveRetornar403AoEditarComPerfilSemPermissao(Perfil perfil) throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-680", List.of(entrada.getId()));

        editar(tokenPara(criarUsuario(perfil)), notaId, corpo("NF-681", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar401AoEditarSemToken() throws Exception {
        mockMvc.perform(put("/api/notas/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("NF-1", remetente.getId(), List.of(UUID.randomUUID()))))
                .andExpect(status().isUnauthorized());
    }

    // ---- PATCH /api/notas/{id}/validar e /cancelar (US29/#291) ----

    private ResultActions validar(String token, UUID notaId) throws Exception {
        return mockMvc.perform(patch("/api/notas/{id}/validar", notaId)
                .header("Authorization", "Bearer " + token));
    }

    private ResultActions cancelar(String token, UUID notaId, String justificativa) throws Exception {
        return mockMvc.perform(patch("/api/notas/{id}/cancelar", notaId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"justificativa\":" + (justificativa == null ? "null" : "\"" + justificativa + "\"") + "}"));
    }

    @Test
    void deveValidarNotaPendenteRegistrandoQuemDecidiuEQuando() throws Exception {
        UUID notaId = registrarNota("NF-700", List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId()));

        validar(tokenNutricionista, notaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDADA"))
                .andExpect(jsonPath("$.decididoPor.email").value(nutricionista.getEmail()))
                .andExpect(jsonPath("$.decididoEm").exists())
                .andExpect(jsonPath("$.justificativaCancelamento").doesNotExist());
    }

    @Test
    void deveCancelarNotaComJustificativaMantendoAsEntradasVinculadas() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNota("NF-710", List.of(entrada.getId()));

        cancelar(tokenNutricionista, notaId, "  Fornecedor emitiu com valor errado  ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"))
                .andExpect(jsonPath("$.justificativaCancelamento").value("Fornecedor emitiu com valor errado"))
                .andExpect(jsonPath("$.decididoPor.email").value(nutricionista.getEmail()))
                .andExpect(jsonPath("$.decididoEm").exists())
                .andExpect(jsonPath("$.entradas[0].movimentacaoId").value(entrada.getId().toString()));

        // A entrada continua vinculada (não volta para a lista de disponíveis) e não foi estornada.
        assertThat(notaRepository.existsByMovimentacaoId(entrada.getId())).isTrue();
        assertThat(movimentacaoRepository.existsById(entrada.getId())).isTrue();
    }

    @Test
    void deveRetornar400AoCancelarSemJustificativa() throws Exception {
        UUID notaId = registrarNota("NF-720", List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId()));

        cancelar(tokenNutricionista, notaId, "   ").andExpect(status().isBadRequest());
        cancelar(tokenNutricionista, notaId, "").andExpect(status().isBadRequest());
        cancelar(tokenNutricionista, notaId, null).andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar409ParaQualquerTransicaoDeNotaJaDecidida() throws Exception {
        UUID validada = registrarNota("NF-730", List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId()));
        UUID cancelada = registrarNota("NF-731", List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId()));
        validar(tokenNutricionista, validada).andExpect(status().isOk());
        cancelar(tokenNutricionista, cancelada, "motivo").andExpect(status().isOk());

        validar(tokenNutricionista, validada).andExpect(status().isConflict());
        cancelar(tokenNutricionista, validada, "motivo").andExpect(status().isConflict());
        validar(tokenNutricionista, cancelada).andExpect(status().isConflict());
        cancelar(tokenNutricionista, cancelada, "motivo").andExpect(status().isConflict());
    }

    @Test
    void deveRetornar404ParaNotaInexistente() throws Exception {
        validar(tokenNutricionista, UUID.randomUUID()).andExpect(status().isNotFound());
        cancelar(tokenNutricionista, UUID.randomUUID(), "motivo").andExpect(status().isNotFound());
    }

    @Test
    void deveRestringirValidarECancelarANutricionista() throws Exception {
        UUID notaId = registrarNota("NF-740", List.of(criarMovimentacao(TipoMovimentacao.ENTRADA).getId()));
        String tokenCozinha = tokenPara(criarUsuario(Perfil.COZINHA));

        validar(tokenCozinha, notaId).andExpect(status().isForbidden());
        cancelar(tokenCozinha, notaId, "motivo").andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/notas/{id}/validar", notaId)).andExpect(status().isUnauthorized());
    }

    // ---- GET /api/notas e /api/notas/{id} (US30/#292) ----

    private UUID registrarNotaEm(String numero, LocalDate data, UUID... movimentacaoIds) throws Exception {
        String resposta = registrar(tokenNutricionista,
                corpo(numero, data.toString(), remetente.getId(), List.of(movimentacaoIds)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(resposta, "$.id"));
    }

    private UUID novaEntrada() {
        return criarMovimentacao(TipoMovimentacao.ENTRADA).getId();
    }

    private ResultActions listarNotas(String token, String query) throws Exception {
        return mockMvc.perform(get("/api/notas" + query).header("Authorization", "Bearer " + token));
    }

    // Paginação opcional com os filtros mantidos (#487).
    @Test
    void devePaginarAListagemMantendoOsFiltrosEAOrdem() throws Exception {
        LocalDate hoje = LocalDate.now();
        UUID maisAntiga = registrarNotaEm("NF-850", hoje.minusDays(3), novaEntrada());
        UUID meio = registrarNotaEm("NF-851", hoje.minusDays(2), novaEntrada());
        UUID maisRecente = registrarNotaEm("NF-852", hoje.minusDays(1), novaEntrada());
        String filtro = "?remetenteId=" + remetente.getId();

        listarNotas(tokenNutricionista, filtro + "&page=0&size=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(maisAntiga.toString()))
                .andExpect(jsonPath("$.content[1].id").value(meio.toString()))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        listarNotas(tokenNutricionista, filtro + "&page=1&size=2")
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(maisRecente.toString()));
        listarNotas(tokenNutricionista, filtro + "&size=2&sort=data,desc")
                .andExpect(jsonPath("$.content[0].id").value(maisRecente.toString()));
        listarNotas(tokenNutricionista, filtro + "&status=VALIDADA&page=0")
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content").isEmpty());
        listarNotas(tokenNutricionista, filtro + "&page=0&sort=fornecedor")
                .andExpect(status().isBadRequest());
        // Sem page/size, a lista de sempre.
        listarNotas(tokenNutricionista, filtro)
                .andExpect(jsonPath("$.length()").value(3));
    }

    // Nas notas as datas são filtros opcionais: só a faixa aceita vale, sem limite de intervalo (#478).
    @Test
    void filtroDeDataDeveRecusarDataForaDaFaixaMasAceitarIntervaloLongo() throws Exception {
        listarNotas(tokenNutricionista, "?dataInicio=1900-01-01").andExpect(status().isBadRequest());
        listarNotas(tokenNutricionista, "?dataFim=3000-12-31").andExpect(status().isBadRequest());
        listarNotas(tokenNutricionista, "?dataInicio=2024-01-01&dataFim=2026-06-30").andExpect(status().isOk());
    }

    @Test
    void deveListarSoAsPendentesDaMaisAntigaParaAMaisRecente() throws Exception {
        LocalDate hoje = LocalDate.now();
        UUID recente = registrarNotaEm("NF-800", hoje, novaEntrada());
        UUID antiga = registrarNotaEm("NF-801", hoje.minusDays(10), novaEntrada());
        UUID validada = registrarNotaEm("NF-802", hoje.minusDays(5), novaEntrada());
        validar(tokenNutricionista, validada).andExpect(status().isOk());

        listarNotas(tokenNutricionista, "?status=PENDENTE&remetenteId=" + remetente.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(antiga.toString()))
                .andExpect(jsonPath("$[1].id").value(recente.toString()))
                .andExpect(jsonPath("$[*].status").value(everyItem(
                        is("PENDENTE"))));
    }

    @Test
    void deveDevolverOResumoComRemetenteQuantidadeDeEntradasEDocumento() throws Exception {
        UUID comDocumento = registrarNotaEm("NF-810", LocalDate.now().minusDays(2), novaEntrada(), novaEntrada());
        UUID semDocumento = registrarNotaEm("NF-811", LocalDate.now().minusDays(1), novaEntrada());
        mockMvc.perform(multipart("/api/notas/{id}/documento", comDocumento)
                        .file(new MockMultipartFile("arquivo", "nota.pdf", "application/pdf",
                                "%PDF-1.7 nota".getBytes()))
                        .header("Authorization", "Bearer " + tokenNutricionista))
                .andExpect(status().isCreated());

        listarNotas(tokenNutricionista, "?remetenteId=" + remetente.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(comDocumento.toString()))
                .andExpect(jsonPath("$[0].numero").value("NF-810"))
                .andExpect(jsonPath("$[0].remetenteNome").value(remetente.getNome()))
                .andExpect(jsonPath("$[0].quantidadeEntradas").value(2))
                .andExpect(jsonPath("$[0].possuiDocumento").value(true))
                .andExpect(jsonPath("$[1].id").value(semDocumento.toString()))
                .andExpect(jsonPath("$[1].quantidadeEntradas").value(1))
                .andExpect(jsonPath("$[1].possuiDocumento").value(false))
                .andExpect(jsonPath("$[0].entradas").doesNotExist());
    }

    @Test
    void deveAplicarOsFiltrosCombinadosESemFiltroDevolverTodas() throws Exception {
        LocalDate hoje = LocalDate.now();
        UUID dentro = registrarNotaEm("NF-820", hoje.minusDays(3), novaEntrada());
        UUID foraDoPeriodo = registrarNotaEm("NF-821", hoje.minusDays(30), novaEntrada());
        UUID cancelada = registrarNotaEm("NF-822", hoje.minusDays(3), novaEntrada());
        cancelar(tokenNutricionista, cancelada, "motivo").andExpect(status().isOk());

        listarNotas(tokenNutricionista, "?status=PENDENTE&remetenteId=" + remetente.getId()
                + "&dataInicio=" + hoje.minusDays(7) + "&dataFim=" + hoje)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(dentro.toString()));

        listarNotas(tokenNutricionista, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem(dentro.toString())))
                .andExpect(jsonPath("$[*].id").value(hasItem(foraDoPeriodo.toString())))
                .andExpect(jsonPath("$[*].id").value(hasItem(cancelada.toString())));
    }

    @Test
    void deveRetornar400ParaPeriodoInvertidoStatusInexistenteOuRemetenteInvalido() throws Exception {
        LocalDate hoje = LocalDate.now();

        listarNotas(tokenNutricionista, "?dataInicio=" + hoje + "&dataFim=" + hoje.minusDays(1))
                .andExpect(status().isBadRequest());
        listarNotas(tokenNutricionista, "?status=INEXISTENTE")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Valor inválido para o parâmetro: status"));
        listarNotas(tokenNutricionista, "?remetenteId=nao-e-uuid")
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveDevolverODetalheCompletoOu404() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        UUID notaId = registrarNotaEm("NF-830", LocalDate.now(), entrada.getId());
        validar(tokenNutricionista, notaId).andExpect(status().isOk());

        mockMvc.perform(get("/api/notas/{id}", notaId).header("Authorization", "Bearer " + tokenNutricionista))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("NF-830"))
                .andExpect(jsonPath("$.status").value("VALIDADA"))
                .andExpect(jsonPath("$.entradas[0].movimentacaoId").value(entrada.getId().toString()))
                .andExpect(jsonPath("$.decididoPor.email").value(nutricionista.getEmail()))
                .andExpect(jsonPath("$.possuiDocumento").value(false));

        mockMvc.perform(get("/api/notas/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer " + tokenNutricionista))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRestringirAConsultaANutricionista() throws Exception {
        UUID notaId = registrarNotaEm("NF-840", LocalDate.now(), novaEntrada());
        String tokenCozinha = tokenPara(criarUsuario(Perfil.COZINHA));

        listarNotas(tokenCozinha, "").andExpect(status().isForbidden());
        mockMvc.perform(get("/api/notas/{id}", notaId).header("Authorization", "Bearer " + tokenCozinha))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/notas")).andExpect(status().isUnauthorized());
    }

    // ---- POST /api/notas/locais (US33/#293) ----

    private ResultActions emitirLocal(String token, UUID remetenteId, String responsavelEntrega,
                                      UUID... movimentacaoIds) throws Exception {
        String ids = Arrays.stream(movimentacaoIds).map(id -> "\"" + id + "\"")
                .collect(Collectors.joining(","));
        return mockMvc.perform(post("/api/notas/locais")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"data":"%s","remetenteId":"%s","movimentacaoIds":[%s],"responsavelEntrega":"%s"}
                        """.formatted(LocalDate.now(), remetenteId, ids, responsavelEntrega)));
    }

    private String emitirLocalEPegarNumero() throws Exception {
        String resposta = emitirLocal(tokenNutricionista, remetente.getId(), "Setor de Agroindústria", novaEntrada())
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.numero");
    }

    // Número fora do formato NL-AAAA-NNNN vira falha de teste com mensagem clara, e não um erro de conversão.
    private static int sequencial(String numero) {
        try {
            return Integer.parseInt(numero.substring(numero.lastIndexOf('-') + 1));
        } catch (NumberFormatException e) {
            throw new AssertionError("Número de nota local fora do formato NL-AAAA-NNNN: " + numero, e);
        }
    }

    @Test
    void deveEmitirNotaLocalPendenteComNumeroGerado() throws Exception {
        int ano = LocalDate.now(ZoneId.of("America/Recife")).getYear();
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);

        emitirLocal(tokenNutricionista, remetente.getId(), "  Setor de Agroindústria  ", entrada.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("LOCAL"))
                .andExpect(jsonPath("$.numero").value(matchesPattern("NL-" + ano + "-\\d{4}")))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.responsavelEntrega").value("Setor de Agroindústria"))
                .andExpect(jsonPath("$.entradas[0].movimentacaoId").value(entrada.getId().toString()));
    }

    @Test
    void deveNumerarEmSequenciaSemReaproveitarONumeroDeNotaCancelada() throws Exception {
        String primeira = emitirLocalEPegarNumero();
        String segunda = emitirLocalEPegarNumero();
        String idSegunda = JsonPath.read(listarNotas(tokenNutricionista, "?tipo=LOCAL&remetenteId=" + remetente.getId())
                .andReturn().getResponse().getContentAsString(), "$[1].id");
        cancelar(tokenNutricionista, UUID.fromString(idSegunda), "Entrega devolvida").andExpect(status().isOk());

        String terceira = emitirLocalEPegarNumero();

        assertThat(sequencial(segunda)).isEqualTo(sequencial(primeira) + 1);
        assertThat(sequencial(terceira)).isEqualTo(sequencial(segunda) + 1);
    }

    @Test
    void deveValidarAEmissaoDaNotaLocal() throws Exception {
        emitirLocal(tokenNutricionista, remetente.getId(), "   ", novaEntrada()).andExpect(status().isBadRequest());
        emitirLocal(tokenNutricionista, UUID.randomUUID(), "Setor", novaEntrada()).andExpect(status().isNotFound());
        emitirLocal(tokenPara(criarUsuario(Perfil.COZINHA)), remetente.getId(), "Setor", novaEntrada())
                .andExpect(status().isForbidden());
    }

    @Test
    void deveManterNumeroETipoAoEditarNotaLocal() throws Exception {
        Movimentacao entrada = criarMovimentacao(TipoMovimentacao.ENTRADA);
        String resposta = emitirLocal(tokenNutricionista, remetente.getId(), "Setor", entrada.getId())
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID notaId = UUID.fromString(JsonPath.read(resposta, "$.id"));
        String numero = JsonPath.read(resposta, "$.numero");

        editar(tokenNutricionista, notaId, corpo("NUMERO-NOVO", remetente.getId(), List.of(entrada.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value(numero))
                .andExpect(jsonPath("$.tipo").value("LOCAL"))
                .andExpect(jsonPath("$.observacoes").value("Entrega parcial"));
    }

    @Test
    void deveManterANotaExternaEFiltrarPorTipo() throws Exception {
        UUID externa = registrarNotaEm("NF-900", LocalDate.now().minusDays(1), novaEntrada());
        String local = emitirLocalEPegarNumero();

        mockMvc.perform(get("/api/notas/{id}", externa).header("Authorization", "Bearer " + tokenNutricionista))
                .andExpect(jsonPath("$.tipo").value("EXTERNA"))
                .andExpect(jsonPath("$.numero").value("NF-900"));
        listarNotas(tokenNutricionista, "?tipo=LOCAL&remetenteId=" + remetente.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].numero").value(local))
                .andExpect(jsonPath("$[0].tipo").value("LOCAL"))
                .andExpect(jsonPath("$[0].responsavelEntrega").value("Setor de Agroindústria"));
        listarNotas(tokenNutricionista, "?tipo=EXTERNA&remetenteId=" + remetente.getId())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(externa.toString()));
    }
}
