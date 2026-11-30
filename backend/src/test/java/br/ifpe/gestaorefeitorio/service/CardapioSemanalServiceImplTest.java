package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.CardapioSemanalDTO;
import br.ifpe.gestaorefeitorio.dto.CardapioSemanalMuralDTO;
import br.ifpe.gestaorefeitorio.model.CardapioSemanal;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.repository.CardapioSemanalRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CardapioSemanalServiceImplTest {

    private final CardapioSemanalRepository repository = mock(CardapioSemanalRepository.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final CardapioSemanalServiceImpl service = new CardapioSemanalServiceImpl(repository, jsonMapper);

    private static CardapioSemanalDTO.Refeicao refeicao(String prato) {
        return new CardapioSemanalDTO.Refeicao("11:30", "- " + prato + " (2 conchas)",
                List.of(new CardapioSemanalDTO.Item("it-1", prato, "2 conchas")), null, "Sem lactose", "120",
                null, null, null, null,
                List.of(new CardapioSemanalDTO.Insumo(UUID.randomUUID(), "Arroz", "kg", new BigDecimal("12.5"))));
    }

    private static CardapioSemanalDTO grade() {
        CardapioSemanalDTO.Dia dia = new CardapioSemanalDTO.Dia(refeicao("Cuscuz"), refeicao("Feijoada"), refeicao("Sopa"));
        return new CardapioSemanalDTO(dia, dia, dia, dia, dia);
    }

    @Test
    void deveGravarAGradeComoJsonComChavesComAcentoNaLinhaDaSemanaVigente() {
        Usuario nutricionista = new Usuario();
        nutricionista.setEmail("nutri@ifpe.edu.br");
        when(repository.findById(CardapioSemanal.ID_SEMANA_VIGENTE)).thenReturn(Optional.empty());

        service.salvar(grade(), nutricionista);

        ArgumentCaptor<CardapioSemanal> salvo = ArgumentCaptor.forClass(CardapioSemanal.class);
        verify(repository).save(salvo.capture());
        assertThat(salvo.getValue().getId()).isEqualTo(CardapioSemanal.ID_SEMANA_VIGENTE);
        assertThat(salvo.getValue().getAtualizadoPor()).isSameAs(nutricionista);
        assertThat(salvo.getValue().getConteudo()).contains("\"Terça\"", "\"Segunda\"", "Feijoada");
    }

    @Test
    void muralDeveManterSoNomesHorarioEObservacoes() {
        CardapioSemanal semana = new CardapioSemanal();
        semana.setConteudo(jsonMapper.writeValueAsString(grade()));
        when(repository.findById(any())).thenReturn(Optional.of(semana));

        CardapioSemanalMuralDTO.Refeicao almoco = service.buscarMural().orElseThrow().terca().almoco();

        assertThat(almoco.horario()).isEqualTo("11:30");
        assertThat(almoco.observacoes()).isEqualTo("Sem lactose");
        assertThat(almoco.itens()).containsExactly(new CardapioSemanalMuralDTO.Item("it-1", "Feijoada"));
        assertThat(almoco.itensSalada()).isNull();
        assertThat(jsonMapper.writeValueAsString(almoco))
                .doesNotContain("quantidade", "2 conchas", "insumosPlanejados", "texto", "120");
    }

    @Test
    void semGradeSalvaDeveDevolverVazio() {
        when(repository.findById(any())).thenReturn(Optional.empty());

        assertThat(service.buscar()).isEmpty();
        assertThat(service.buscarMural()).isEmpty();
    }
}
