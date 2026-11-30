package br.ifpe.gestaorefeitorio.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * O que as TVs podem ver sem login (#508): horário, nome dos pratos e saladas e observações.
 * Ficam de fora a quantidade de cada item, as pessoas estimadas, os insumos planejados e o texto livre,
 * que leva as quantidades entre parênteses. Sem o texto, o front monta a lista a partir dos nomes.
 */
public record CardapioSemanalMuralDTO(
        @JsonProperty("Segunda") Dia segunda,
        @JsonProperty("Terça") Dia terca,
        @JsonProperty("Quarta") Dia quarta,
        @JsonProperty("Quinta") Dia quinta,
        @JsonProperty("Sexta") Dia sexta
) {

    public record Dia(Refeicao cafe, Refeicao almoco, Refeicao jantar) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Refeicao(
            String horario,
            List<Item> itens,
            List<Item> itensSalada,
            String observacoes,
            String pratoPrincipal,
            String acompanhamentos,
            String saladaSobremesa,
            String bebida
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(String id, String nome) {
    }
}
