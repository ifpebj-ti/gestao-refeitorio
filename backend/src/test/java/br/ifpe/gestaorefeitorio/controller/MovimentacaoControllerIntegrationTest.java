package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.OrigemMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.TipoMovimentacao;
import br.ifpe.gestaorefeitorio.repository.LocalArmazenamentoRepository;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;

/**
 * Testes de integração ponta a ponta do registro de entrada de produto
 * (US07/#84) e de anexar/consultar foto de movimentação (US08/#88),
 * cobrindo os critérios de aceite da #86 e da #89.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class MovimentacaoControllerIntegrationTest {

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
        return tokenDe(criarUsuario(perfil));
    }

    private String tokenDe(Usuario usuario) {
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private Movimentacao criarMovimentacao() {
        return criarMovimentacao(criarUsuario(Perfil.COZINHA));
    }

    private Movimentacao criarMovimentacao(Usuario responsavel) {
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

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

    private Produto criarProduto() {
        Produto produto = new Produto();
        produto.setNome("Arroz " + UUID.randomUUID());
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        return produtoRepository.save(produto);
    }

    private LocalArmazenamento criarLocal() {
        LocalArmazenamento local = new LocalArmazenamento();
        local.setNome("Despensa " + UUID.randomUUID());
        return localArmazenamentoRepository.save(local);
    }

    private String corpoValido(UUID produtoId, UUID localId) {
        return corpoValido(produtoId, localId, "10");
    }

    private String corpoValido(UUID produtoId, UUID localId, String quantidade) {
        return """
                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"2026-01-10","origem":"EXTERNA","valor":50.00}
                """.formatted(produtoId, localId, quantidade);
    }

    private String corpoSaidaValido(UUID produtoId, UUID localId, String quantidade) {
        return """
                {"produtoId":"%s","localId":"%s","quantidade":%s,"data":"2026-01-10","tipoSaida":"CONSUMO"}
                """.formatted(produtoId, localId, quantidade);
    }

    private String corpoComDataValidade(UUID produtoId, UUID localId, String data, String dataValidade) {
        return """
                {"produtoId":"%s","localId":"%s","quantidade":10,"data":"%s","origem":"EXTERNA","valor":50.00,"dataValidade":"%s"}
                """.formatted(produtoId, localId, data, dataValidade);
    }

    @Test
    void deveRetornar201AoRegistrarEntradaValidaEAumentarSaldo() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.quantidade").value(10))
                .andExpect(jsonPath("$.saldoAtual").value(10));
    }

    private String corpoComLote(UUID produtoId, UUID localId, String lote) {
        return """
                {"produtoId":"%s","localId":"%s","quantidade":10,"data":"2026-01-10","origem":"EXTERNA","valor":50.00,"lote":"%s"}
                """.formatted(produtoId, localId, lote);
    }

    @Test
    void deveGravarLoteNaEntradaEDevolverNoExtratoDoProduto() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoComLote(produto.getId(), local.getId(), "L-2026-01")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lote").value("L-2026-01"));

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/movimentacoes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lote").value("L-2026-01"));
    }

    @Test
    void deveRegistrarEntradaSemLoteComLoteNulo() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lote").value(nullValue()));
    }

    @Test
    void deveRetornar400QuandoLoteExcede50Caracteres() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoComLote(produto.getId(), local.getId(), "L".repeat(51))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404QuandoProdutoInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(UUID.randomUUID(), local.getId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar404QuandoLocalInexistente() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar400QuandoQuantidadeZeroOuNegativa() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId":"%s","localId":"%s","quantidade":0,"data":"2026-01-10","origem":"EXTERNA","valor":50.00}
                                """.formatted(produto.getId(), local.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoCamposObrigatoriosAusentes() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar403QuandoPerfilAdmin() throws Exception {
        String token = tokenPara(Perfil.ADMIN);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar403QuandoPerfilCozinhaRegistraEntrada() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();
        long totalAntes = movimentacaoRepository.count();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId())))
                .andExpect(status().isForbidden());

        assertEquals(totalAntes, movimentacaoRepository.count());
    }

    @Test
    void deveAutorizarQuandoPerfilNutricionista() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId())))
                .andExpect(status().isCreated());
    }

    @Test
    void deveRetornar201AoRegistrarSaidaValidaEReduzirSaldo() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        String tokenNutri = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + tokenNutri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), local.getId(), "4")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("SAIDA"))
                .andExpect(jsonPath("$.tipoSaida").value("CONSUMO"))
                .andExpect(jsonPath("$.saldoAtual").value(6));
    }

    @Test
    void deveRetornar404QuandoProdutoInexistenteNaSaida() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(UUID.randomUUID(), local.getId(), "4")))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar404QuandoLocalInexistenteNaSaida() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto();

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), UUID.randomUUID(), "4")))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar400QuandoQuantidadeZeroOuNegativaNaSaida() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), local.getId(), "0")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoTipoSaidaAusente() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId":"%s","localId":"%s","quantidade":4,"data":"2026-01-10"}
                                """.formatted(produto.getId(), local.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar403QuandoPerfilAdminNaSaida() throws Exception {
        String token = tokenPara(Perfil.ADMIN);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), local.getId(), "4")))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveAutorizarQuandoPerfilNutricionistaNaSaida() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId(), "10")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), local.getId(), "4")))
                .andExpect(status().isCreated());
    }

    @Test
    void deveRetornar409QuandoSaidaMaiorQueSaldoDisponivel() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        String tokenNutri = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + tokenNutri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId(), "2")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), local.getId(), "5")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value(containsString("2")));
    }

    @Test
    void devePermitirSaidaQuandoQuantidadeIgualAoSaldoDisponivel() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        String tokenNutri = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + tokenNutri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId(), "2")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), local.getId(), "2")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoAtual").value(0));
    }

    @Test
    void deveRetornar409QuandoSaldoSuficienteEmOutroLocalMasNaoNoLocalDaSaida() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        String tokenNutri = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento localComEstoque = criarLocal();
        LocalArmazenamento localSemEstoque = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + tokenNutri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), localComEstoque.getId(), "10")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), localSemEstoque.getId(), "1")))
                .andExpect(status().isConflict());
    }

    @Test
    void naoDevePersistirMovimentacaoQuandoSaidaBloqueadaPorSaldoInsuficiente() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        String tokenNutri = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + tokenNutri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId(), "2")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/movimentacoes/saida")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoSaidaValido(produto.getId(), local.getId(), "5")))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/produtos/" + produto.getId() + "/movimentacoes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private static byte[] bytesJpeg() {
        return new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46 };
    }

    private static byte[] bytesPng() {
        return new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D };
    }

    @Test
    void deveAnexarFotoValidaEDepoisRecuperarOsMesmosBytes() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA);
        String token = tokenDe(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);
        byte[] bytesOriginais = bytesJpeg();
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "foto.jpg", "image/jpeg", bytesOriginais);

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/jpeg"));

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"movimentacao-"
                        + movimentacao.getId() + "-foto.jpg\"; filename*=UTF-8''movimentacao-"
                        + movimentacao.getId() + "-foto.jpg"))
                .andExpect(header().stringValues("X-Content-Type-Options", "nosniff"))
                .andExpect(header().stringValues("Cache-Control", "no-store"))
                .andExpect(content -> assertArrayEquals(bytesOriginais, content.getResponse().getContentAsByteArray()));
    }

    @Test
    void deveRetornar400AoAnexarTipoDeArquivoNaoPermitido() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA);
        String token = tokenDe(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "documento.pdf", "application/pdf", "conteudo".getBytes());

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400AoAnexarScriptDisfarcadoDeJpg() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA);
        String token = tokenDe(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);
        MockMultipartFile arquivo = new MockMultipartFile(
                "arquivo", "foto.jpg", "image/jpeg", "#!/bin/sh\necho invadido\n".getBytes());

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar400AoAnexarExecutavelDisfarcadoDePng() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA);
        String token = tokenDe(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);
        byte[] executavel = { 0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00 };
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "foto.png", "image/png", executavel);

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveAnexarPngValidoERecuperarComContentTypePng() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA);
        String token = tokenDe(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);
        byte[] bytesOriginais = bytesPng();
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "foto.png", "image/png", bytesOriginais);

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"));

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(content -> assertArrayEquals(bytesOriginais, content.getResponse().getContentAsByteArray()));
    }

    @Test
    void deveRetornar400AoAnexarArquivoAcimaDoLimite() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA);
        String token = tokenDe(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);
        MockMultipartFile arquivo = new MockMultipartFile(
                "arquivo", "foto.jpg", "image/jpeg", new byte[6 * 1024 * 1024]);

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404AoAnexarFotoEmMovimentacaoInexistente() throws Exception {
        String token = tokenPara(Perfil.COZINHA);
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "foto.jpg", "image/jpeg", bytesJpeg());

        mockMvc.perform(multipart("/api/movimentacoes/" + UUID.randomUUID() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar404AoBuscarFotoDeMovimentacaoSemFotoAnexada() throws Exception {
        Usuario cozinha = criarUsuario(Perfil.COZINHA);
        String token = tokenDe(cozinha);
        Movimentacao movimentacao = criarMovimentacao(cozinha);

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar403AoAnexarFotoComPerfilAdmin() throws Exception {
        String token = tokenPara(Perfil.ADMIN);
        Movimentacao movimentacao = criarMovimentacao();
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "foto.jpg", "image/jpeg", bytesJpeg());

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(arquivo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    // Restrições por perfil e posse da foto e do histórico (#474).
    private Movimentacao movimentacaoComFotoDe(Usuario dono) throws Exception {
        Movimentacao movimentacao = criarMovimentacao(dono);
        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(new MockMultipartFile("arquivo", "foto.jpg", "image/jpeg", bytesJpeg()))
                        .header("Authorization", "Bearer " + tokenDe(dono)))
                .andExpect(status().isCreated());
        return movimentacao;
    }

    @Test
    void nutricionistaDeveVerFotoDeMovimentacaoRegistradaPorOutroUsuario() throws Exception {
        Movimentacao movimentacao = movimentacaoComFotoDe(criarUsuario(Perfil.COZINHA));

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.NUTRICIONISTA)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"));
    }

    @Test
    void cozinhaDeveReceber404AoBuscarFotoDeMovimentacaoDeOutroUsuario() throws Exception {
        Movimentacao movimentacao = movimentacaoComFotoDe(criarUsuario(Perfil.NUTRICIONISTA));

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.COZINHA)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Movimentação sem foto anexada: " + movimentacao.getId()));
    }

    @Test
    void cozinhaNaoDeveSubstituirFotoDeMovimentacaoDeOutroUsuario() throws Exception {
        Usuario nutricionista = criarUsuario(Perfil.NUTRICIONISTA);
        Movimentacao movimentacao = movimentacaoComFotoDe(nutricionista);
        byte[] fotoOriginal = bytesJpeg();

        mockMvc.perform(multipart("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .file(new MockMultipartFile("arquivo", "foto.png", "image/png", bytesPng()))
                        .header("Authorization", "Bearer " + tokenPara(Perfil.COZINHA)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + tokenDe(nutricionista)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(content -> assertArrayEquals(fotoOriginal, content.getResponse().getContentAsByteArray()));
    }

    @Test
    void deveRetornar403AoBuscarFotoComPerfilAdmin() throws Exception {
        Movimentacao movimentacao = movimentacaoComFotoDe(criarUsuario(Perfil.COZINHA));

        mockMvc.perform(get("/api/movimentacoes/" + movimentacao.getId() + "/foto")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRetornar403AoListarHistoricoComPerfilAdmin() throws Exception {
        mockMvc.perform(get("/api/movimentacoes")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void cozinhaENutricionistaDevemListarOHistoricoCompletoIncluindoMovimentacoesDeOutros() throws Exception {
        Movimentacao deOutro = criarMovimentacao(criarUsuario(Perfil.NUTRICIONISTA));

        for (Perfil perfil : new Perfil[] { Perfil.COZINHA, Perfil.NUTRICIONISTA }) {
            mockMvc.perform(get("/api/movimentacoes")
                            .header("Authorization", "Bearer " + tokenPara(perfil)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(deOutro.getId().toString())));
        }
    }

    @Test
    void deveRetornar401AoListarHistoricoSemToken() throws Exception {
        mockMvc.perform(get("/api/movimentacoes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRetornar201ComDataValidadeAoRegistrarEntradaComDataValidadeInformada() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoComDataValidade(produto.getId(), local.getId(), "2026-01-10", "2026-02-10")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataValidade").value("2026-02-10"));
    }

    @Test
    void deveRetornar201SemDataValidadeQuandoNaoInformada() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoValido(produto.getId(), local.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataValidade").doesNotExist());
    }

    @Test
    void deveRetornar400QuandoDataValidadeAnteriorADataDaMovimentacao() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        Produto produto = criarProduto();
        LocalArmazenamento local = criarLocal();

        mockMvc.perform(post("/api/movimentacoes/entrada")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoComDataValidade(produto.getId(), local.getId(), "2026-01-10", "2026-01-05")))
                .andExpect(status().isBadRequest());
    }
}
