package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.stream.Stream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A checagem de perfil acontece antes da leitura e da validação do corpo (#490): quem não tem permissão recebe
 * sempre o mesmo 403, sem as mensagens de validação que revelariam a estrutura do endpoint.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class AutorizacaoAntesDaValidacaoIntegrationTest {

    // Corpo sem nenhum campo obrigatório e ID que não é UUID: para quem tem permissão, os dois dariam 400.
    private static final String CORPO_INVALIDO = "{}";
    private static final String ID_INVALIDO = "nao-e-uuid";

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

    private String tokenPara(Perfil perfil) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário " + perfil);
        usuario.setEmail(perfil + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        return jwtService.gerarToken(usuarioRepository.save(usuario));
    }

    /** Todos os endpoints de escrita restritos, cada um com um perfil que não tem permissão. */
    static Stream<Arguments> escritasRestritas() {
        return Stream.of(
                Arguments.of("POST", "/api/produtos", Perfil.COZINHA),
                Arguments.of("PATCH", "/api/produtos/" + ID_INVALIDO + "/unidade-medida", Perfil.COZINHA),
                Arguments.of("PATCH", "/api/produtos/" + ID_INVALIDO + "/quantidade-minima", Perfil.COZINHA),
                Arguments.of("PATCH", "/api/produtos/" + ID_INVALIDO + "/valor-referencia", Perfil.COZINHA),
                Arguments.of("PATCH", "/api/produtos/" + ID_INVALIDO + "/controle-validade", Perfil.COZINHA),
                Arguments.of("DELETE", "/api/produtos/" + ID_INVALIDO, Perfil.COZINHA),
                Arguments.of("POST", "/api/movimentacoes/entrada", Perfil.COZINHA),
                Arguments.of("POST", "/api/movimentacoes/saida", Perfil.ADMIN),
                Arguments.of("POST", "/api/producoes-internas", Perfil.ADMIN),
                Arguments.of("POST", "/api/cardapios", Perfil.COZINHA),
                Arguments.of("PUT", "/api/cardapios/" + ID_INVALIDO, Perfil.COZINHA),
                Arguments.of("DELETE", "/api/cardapios/" + ID_INVALIDO, Perfil.COZINHA),
                Arguments.of("PUT", "/api/cardapio-semanal", Perfil.COZINHA),
                Arguments.of("POST", "/api/notas", Perfil.COZINHA),
                Arguments.of("POST", "/api/notas/locais", Perfil.COZINHA),
                Arguments.of("PUT", "/api/notas/" + ID_INVALIDO, Perfil.COZINHA),
                Arguments.of("PATCH", "/api/notas/" + ID_INVALIDO + "/validar", Perfil.COZINHA),
                Arguments.of("PATCH", "/api/notas/" + ID_INVALIDO + "/cancelar", Perfil.COZINHA),
                Arguments.of("POST", "/api/remetentes", Perfil.COZINHA),
                Arguments.of("PUT", "/api/remetentes/" + ID_INVALIDO, Perfil.COZINHA),
                Arguments.of("PATCH", "/api/remetentes/" + ID_INVALIDO + "/inativar", Perfil.COZINHA),
                Arguments.of("PATCH", "/api/remetentes/" + ID_INVALIDO + "/reativar", Perfil.COZINHA),
                Arguments.of("POST", "/api/usuarios", Perfil.NUTRICIONISTA),
                Arguments.of("PATCH", "/api/usuarios/" + ID_INVALIDO, Perfil.NUTRICIONISTA),
                Arguments.of("PATCH", "/api/usuarios/" + ID_INVALIDO + "/desativar", Perfil.NUTRICIONISTA),
                Arguments.of("PATCH", "/api/usuarios/" + ID_INVALIDO + "/reativar", Perfil.NUTRICIONISTA),
                Arguments.of("PUT", "/api/usuarios/" + ID_INVALIDO + "/senha", Perfil.NUTRICIONISTA),
                Arguments.of("DELETE", "/api/usuarios/" + ID_INVALIDO + "/senha", Perfil.NUTRICIONISTA),
                Arguments.of("POST", "/api/usuarios/" + ID_INVALIDO + "/convite", Perfil.COZINHA),
                Arguments.of("POST", "/api/usuarios/" + ID_INVALIDO + "/anonimizar", Perfil.NUTRICIONISTA));
    }

    @ParameterizedTest(name = "{2} em {0} {1} recebe 403")
    @MethodSource("escritasRestritas")
    void perfilSemPermissaoComCorpoInvalidoDeveReceber403(String metodo, String caminho, Perfil perfil)
            throws Exception {
        MockHttpServletRequestBuilder requisicao = request(HttpMethod.valueOf(metodo), caminho)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CORPO_INVALIDO);

        esperar403(requisicao, perfil);
    }

    @Test
    void jsonMalformadoDeQuemNaoTemPermissaoDeveReceber403() throws Exception {
        esperar403(post("/api/produtos").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":"),
                Perfil.COZINHA);
    }

    @Test
    void uploadsDeQuemNaoTemPermissaoDevemReceber403() throws Exception {
        esperar403(multipart("/api/notas/" + ID_INVALIDO + "/documento"), Perfil.COZINHA);
        esperar403(multipart("/api/movimentacoes/" + ID_INVALIDO + "/foto"), Perfil.ADMIN);
    }

    @Test
    void consultaSemOsParametrosObrigatoriosDeQuemNaoTemPermissaoDeveReceber403() throws Exception {
        esperar403(get("/api/relatorios/mensal"), Perfil.COZINHA);
    }

    @Test
    void perfilComPermissaoContinuaRecebendoAsMensagensDeValidacao() throws Exception {
        mockMvc.perform(post("/api/produtos")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.NUTRICIONISTA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPO_INVALIDO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.nome").value("nome é obrigatório"));

        mockMvc.perform(get("/api/relatorios/mensal")
                        .header("Authorization", "Bearer " + tokenPara(Perfil.NUTRICIONISTA)))
                .andExpect(status().isBadRequest());
    }

    private void esperar403(AbstractMockHttpServletRequestBuilder<?> requisicao, Perfil perfil) throws Exception {
        mockMvc.perform(requisicao.header("Authorization", "Bearer " + tokenPara(perfil)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("Acesso negado para o perfil atual"))
                .andExpect(jsonPath("$.erros").doesNotExist());
    }
}
