package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cardápio semanal no backend (#508): escrita só pela NUTRICIONISTA, leitura completa para quem opera a cozinha
 * e mural público para as TVs, sem quantidades, pessoas estimadas, insumos nem o texto livre.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class CardapioSemanalControllerIntegrationTest {

    private static final String PRODUTO = "a0a0a0a0-0000-0000-0000-000000000001";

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
        usuario.setEmail(perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        usuario.setAtivo(true);
        usuarioRepository.save(usuario);
        return jwtService.gerarToken(usuario.getEmail(), usuario.getPerfil().name());
    }

    private static String refeicao(String prato) {
        return """
                {"horario":"11:30","texto":"- %1$s (2 conchas)","observacoes":"Sem lactose",
                 "quantidadePessoas":"120",
                 "itens":[{"id":"it-1","nome":"%1$s","quantidade":"2 conchas"}],
                 "itensSalada":[{"id":"sal-1","nome":"Alface","quantidade":"1 folha"}],
                 "insumosPlanejados":[{"produtoId":"%2$s","nome":"Arroz","unidadeMedida":"kg","quantidadeTotal":12.5}]}
                """.formatted(prato, PRODUTO);
    }

    private static String dia(String prato) {
        return "{\"cafe\":" + refeicao("Cuscuz") + ",\"almoco\":" + refeicao(prato) + ",\"jantar\":" + refeicao("Sopa") + "}";
    }

    private static String grade(String pratoDaSegunda) {
        return "{\"Segunda\":" + dia(pratoDaSegunda) + ",\"Terça\":" + dia("Feijoada") + ",\"Quarta\":" + dia("Frango")
                + ",\"Quinta\":" + dia("Peixe") + ",\"Sexta\":" + dia("Macarronada") + "}";
    }

    private ResultActions salvar(String token, String corpo) throws Exception {
        return mockMvc.perform(put("/api/cardapio-semanal")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    @Test
    void nutricionistaDeveSalvarEOBuscarDevolverAGradeCompletaComAsChavesComAcento() throws Exception {
        String nutricionista = tokenPara(Perfil.NUTRICIONISTA);

        salvar(nutricionista, grade("Arroz com galinha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Segunda.almoco.itens[0].nome").value("Arroz com galinha"));

        mockMvc.perform(get("/api/cardapio-semanal").header("Authorization", "Bearer " + tokenPara(Perfil.COZINHA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['Terça'].almoco.itens[0].nome").value("Feijoada"))
                .andExpect(jsonPath("$.Segunda.almoco.quantidadePessoas").value("120"))
                .andExpect(jsonPath("$.Segunda.almoco.itens[0].quantidade").value("2 conchas"))
                .andExpect(jsonPath("$.Segunda.almoco.insumosPlanejados[0].produtoId").value(PRODUTO))
                .andExpect(jsonPath("$.Segunda.almoco.insumosPlanejados[0].quantidadeTotal").value(12.5));
    }

    @Test
    void segundoSalvamentoDeveSubstituirAGrade() throws Exception {
        String nutricionista = tokenPara(Perfil.NUTRICIONISTA);
        salvar(nutricionista, grade("Arroz com galinha")).andExpect(status().isOk());

        salvar(nutricionista, grade("Baião de dois")).andExpect(status().isOk());

        mockMvc.perform(get("/api/cardapio-semanal").header("Authorization", "Bearer " + nutricionista))
                .andExpect(jsonPath("$.Segunda.almoco.itens[0].nome").value("Baião de dois"));
    }

    @Test
    void muralDeveSerPublicoESemQuantidadesPessoasInsumosNemTextoLivre() throws Exception {
        salvar(tokenPara(Perfil.NUTRICIONISTA), grade("Arroz com galinha")).andExpect(status().isOk());

        mockMvc.perform(get("/api/cardapio-semanal/mural"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.Segunda.almoco.horario").value("11:30"))
                .andExpect(jsonPath("$.Segunda.almoco.itens[0].nome").value("Arroz com galinha"))
                .andExpect(jsonPath("$.Segunda.almoco.itensSalada[0].nome").value("Alface"))
                .andExpect(jsonPath("$.Segunda.almoco.observacoes").value("Sem lactose"))
                .andExpect(jsonPath("$['Terça'].almoco.itens[0].nome").value("Feijoada"))
                .andExpect(content().string(not(containsString("quantidade"))))
                .andExpect(content().string(not(containsString("2 conchas"))))
                .andExpect(content().string(not(containsString("insumosPlanejados"))))
                .andExpect(content().string(not(containsString(PRODUTO))))
                .andExpect(content().string(not(containsString("\"texto\""))));
    }

    @Test
    void semGradeSalvaAsLeiturasDevemResponder204() throws Exception {
        mockMvc.perform(get("/api/cardapio-semanal/mural")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/cardapio-semanal").header("Authorization", "Bearer " + tokenPara(Perfil.COZINHA)))
                .andExpect(status().isNoContent());
    }

    @Test
    void somenteNutricionistaPodeSalvar() throws Exception {
        salvar(tokenPara(Perfil.COZINHA), grade("Arroz")).andExpect(status().isForbidden());
        salvar(tokenPara(Perfil.ADMIN), grade("Arroz")).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/cardapio-semanal").contentType(MediaType.APPLICATION_JSON).content(grade("Arroz")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/cardapio-semanal/mural")).andExpect(status().isNoContent());
    }

    @Test
    void gradeCompletaExigeLoginENaoEhDoAdmin() throws Exception {
        mockMvc.perform(get("/api/cardapio-semanal")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/cardapio-semanal").header("Authorization", "Bearer " + tokenPara(Perfil.ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void muralNaoAceitaEscrita() throws Exception {
        mockMvc.perform(post("/api/cardapio-semanal/mural").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // Horário com o mesmo limite do front (#477): 50 caracteres.
    @Test
    void horarioDeveAceitarAte50Caracteres() throws Exception {
        String nutricionista = tokenPara(Perfil.NUTRICIONISTA);

        salvar(nutricionista, grade("Arroz").replace("\"11:30\"", "\"" + "h".repeat(50) + "\""))
                .andExpect(status().isOk());
        salvar(nutricionista, grade("Arroz").replace("\"11:30\"", "\"" + "h".repeat(51) + "\""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRecusarGradeInvalidaCom400() throws Exception {
        String nutricionista = tokenPara(Perfil.NUTRICIONISTA);

        // Dia ausente.
        salvar(nutricionista, grade("Arroz").replace(",\"Sexta\":" + dia("Macarronada"), ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.sexta").value("Sexta é obrigatória"));
        // Nome de prato em branco.
        salvar(nutricionista, grade(""))
                .andExpect(status().isBadRequest());
        // Texto acima do limite.
        salvar(nutricionista, grade("Arroz").replace("- Arroz (2 conchas)", "x".repeat(4001)))
                .andExpect(status().isBadRequest());
        // Insumo com quantidade negativa.
        salvar(nutricionista, grade("Arroz").replace("12.5", "-1"))
                .andExpect(status().isBadRequest());
        // produtoId que não é UUID: o corpo nem é lido.
        salvar(nutricionista, grade("Arroz").replace(PRODUTO, "nao-e-uuid"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/cardapio-semanal/mural")).andExpect(status().isNoContent());
    }
}
