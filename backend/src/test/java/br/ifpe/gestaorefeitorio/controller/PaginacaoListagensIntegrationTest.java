package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Remetente;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.OrigemMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.TipoMovimentacao;
import br.ifpe.gestaorefeitorio.repository.LocalArmazenamentoRepository;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import br.ifpe.gestaorefeitorio.repository.RemetenteRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Paginação opcional das listagens (#487): com page/size, o envelope {content, page, size, totalElements,
 * totalPages}; sem eles, a lista inteira de sempre, que telas como consumo e alertas usam.
 * Os nomes levam um prefixo único por teste para contar só o que o próprio teste criou.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class PaginacaoListagensIntegrationTest {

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
    private RemetenteRepository remetenteRepository;

    @Autowired
    private MovimentacaoRepository movimentacaoRepository;

    @Autowired
    private LocalArmazenamentoRepository localArmazenamentoRepository;

    @Autowired
    private JwtService jwtService;

    private Usuario criarUsuario(Perfil perfil, String nome) {
        Usuario usuario = new Usuario();
        usuario.setNome(nome);
        usuario.setEmail(perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    private String tokenPara(Perfil perfil) {
        Usuario usuario = criarUsuario(perfil, "Usuário " + perfil);
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private Produto criarProduto(String nome, String categoria) {
        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setCategoria(categoria);
        produto.setUnidadeMedida("kg");
        return produtoRepository.save(produto);
    }

    private ResultActions listar(String token, String url) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    @Test
    void produtosDevemPaginarComTamanhoPadraoEFiltroDeCategoria() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);
        String categoria = "Categoria " + UUID.randomUUID();
        for (int i = 1; i <= 25; i++) {
            criarProduto(String.format("Produto %02d", i), categoria);
        }

        listar(token, "/api/produtos?categoria=" + categoria + "&page=0")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(20))
                .andExpect(jsonPath("$.content[0].nome").value("Produto 01"))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(2));
        listar(token, "/api/produtos?categoria=" + categoria + "&page=1")
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.content[4].nome").value("Produto 25"));
        listar(token, "/api/produtos?categoria=" + categoria + "&page=0&size=3&sort=nome,desc")
                .andExpect(jsonPath("$.content[0].nome").value("Produto 25"));
        // Página além do fim: vazia, com os totais certos.
        listar(token, "/api/produtos?categoria=" + categoria + "&page=9&size=10")
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.page").value(9));
        // Sem page/size, a lista inteira de sempre.
        listar(token, "/api/produtos?categoria=" + categoria)
                .andExpect(jsonPath("$.length()").value(25));
    }

    @Test
    void tamanhoAcimaDoMaximoDeveSerLimitadoA100() throws Exception {
        listar(tokenPara(Perfil.NUTRICIONISTA), "/api/produtos?page=0&size=500")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void parametrosInvalidosDevemResponder400() throws Exception {
        String token = tokenPara(Perfil.NUTRICIONISTA);

        listar(token, "/api/produtos?page=-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("page não pode ser negativo"));
        listar(token, "/api/produtos?page=0&sort=saldoAtual")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(containsString("sort só aceita")));
        listar(token, "/api/produtos?page=0&sort=nome,cima").andExpect(status().isBadRequest());
        listar(token, "/api/produtos?page=abc").andExpect(status().isBadRequest());
    }

    @Test
    void usuariosDevemPaginarOrdenadosPorNome() throws Exception {
        String prefixo = "Pag-" + UUID.randomUUID() + " ";
        criarUsuario(Perfil.COZINHA, prefixo + "C");
        criarUsuario(Perfil.COZINHA, prefixo + "A");
        criarUsuario(Perfil.COZINHA, prefixo + "B");
        String token = tokenPara(Perfil.ADMIN);

        listar(token, "/api/usuarios?page=0&size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.nome == '" + prefixo + "A')]").exists())
                .andExpect(jsonPath("$.totalElements").isNumber());
        listar(token, "/api/usuarios?page=0&size=100&sort=email").andExpect(status().isOk());
        listar(token, "/api/usuarios?page=0&sort=senhaHash").andExpect(status().isBadRequest());
        listar(token, "/api/usuarios").andExpect(jsonPath("$").isArray());
    }

    @Test
    void remetentesDevemPaginarComFiltroDeAtivo() throws Exception {
        String prefixo = "Remetente " + UUID.randomUUID() + " ";
        for (String sufixo : new String[] { "A", "B", "C" }) {
            Remetente remetente = new Remetente();
            remetente.setNome(prefixo + sufixo);
            remetente.setAtivo(!sufixo.equals("C"));
            remetenteRepository.save(remetente);
        }
        String token = tokenPara(Perfil.NUTRICIONISTA);

        listar(token, "/api/remetentes?ativo=false&page=0&size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.nome == '" + prefixo + "C')]").exists())
                .andExpect(jsonPath("$.content[?(@.nome == '" + prefixo + "A')]").doesNotExist());
        listar(token, "/api/remetentes?ativo=false").andExpect(jsonPath("$").isArray());
    }

    @Test
    void movimentacoesDevemPaginarDaMaisRecenteParaAMaisAntiga() throws Exception {
        Produto produto = criarProduto("Arroz " + UUID.randomUUID(), "Grãos");
        LocalArmazenamento local = localArmazenamentoRepository.findAll().getFirst();
        Usuario responsavel = criarUsuario(Perfil.NUTRICIONISTA, "Responsável");
        for (int dias = 1; dias <= 3; dias++) {
            Movimentacao entrada = new Movimentacao();
            entrada.setProduto(produto);
            entrada.setLocal(local);
            entrada.setTipo(TipoMovimentacao.ENTRADA);
            entrada.setOrigem(OrigemMovimentacao.EXTERNA);
            entrada.setQuantidade(BigDecimal.ONE);
            entrada.setValor(BigDecimal.TEN);
            // Datas no futuro, para estas ficarem na frente de qualquer outra do banco na ordem padrão.
            entrada.setData(LocalDate.now().plusYears(10).plusDays(dias));
            entrada.setResponsavel(responsavel);
            movimentacaoRepository.save(entrada);
        }
        String token = tokenPara(Perfil.COZINHA);

        listar(token, "/api/movimentacoes?page=0&size=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].data").value(LocalDate.now().plusYears(10).plusDays(3).toString()))
                .andExpect(jsonPath("$.content[1].data").value(LocalDate.now().plusYears(10).plusDays(2).toString()));
        listar(token, "/api/movimentacoes?page=0&sort=fornecedor").andExpect(status().isBadRequest());
        listar(token, "/api/movimentacoes").andExpect(jsonPath("$").isArray());
    }

    @Test
    void paginacaoNaoMudaAsPermissoes() throws Exception {
        listar(tokenPara(Perfil.COZINHA), "/api/usuarios?page=0").andExpect(status().isForbidden());
        listar(tokenPara(Perfil.ADMIN), "/api/movimentacoes?page=0").andExpect(status().isForbidden());
        mockMvc.perform(get("/api/produtos?page=0")).andExpect(status().isUnauthorized());
    }
}
