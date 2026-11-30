package br.ifpe.gestaorefeitorio.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Grade completa do cardápio semanal (#508), no mesmo formato JSON que a tela /cardapio já usa
 * (chaves dos dias com acento). Antes, a rota local do Next.js gravava qualquer JSON em arquivo;
 * aqui cada campo tem tipo e limite de tamanho.
 */
public record CardapioSemanalDTO(
        @JsonProperty("Segunda") @NotNull(message = "Segunda é obrigatória") @Valid Dia segunda,
        @JsonProperty("Terça") @NotNull(message = "Terça é obrigatória") @Valid Dia terca,
        @JsonProperty("Quarta") @NotNull(message = "Quarta é obrigatória") @Valid Dia quarta,
        @JsonProperty("Quinta") @NotNull(message = "Quinta é obrigatória") @Valid Dia quinta,
        @JsonProperty("Sexta") @NotNull(message = "Sexta é obrigatória") @Valid Dia sexta
) {

    public record Dia(
            @NotNull(message = "cafe é obrigatório") @Valid Refeicao cafe,
            @NotNull(message = "almoco é obrigatório") @Valid Refeicao almoco,
            @NotNull(message = "jantar é obrigatório") @Valid Refeicao jantar
    ) {
    }

    // Todos os campos são opcionais, como no front; os nulos ficam fora do JSON.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Refeicao(
            @Size(max = 20, message = "horario pode ter no máximo 20 caracteres") String horario,
            @Size(max = 4000, message = "texto pode ter no máximo 4000 caracteres") String texto,
            @Size(max = 60, message = "itens pode ter no máximo 60 itens") List<@Valid @NotNull Item> itens,
            @Size(max = 60, message = "itensSalada pode ter no máximo 60 itens") List<@Valid @NotNull Item> itensSalada,
            @Size(max = 1000, message = "observacoes pode ter no máximo 1000 caracteres") String observacoes,
            @Size(max = 10, message = "quantidadePessoas pode ter no máximo 10 caracteres") String quantidadePessoas,
            @Size(max = 500) String pratoPrincipal,
            @Size(max = 500) String acompanhamentos,
            @Size(max = 500) String saladaSobremesa,
            @Size(max = 500) String bebida,
            @Size(max = 100, message = "insumosPlanejados pode ter no máximo 100 itens")
            List<@Valid @NotNull Insumo> insumosPlanejados
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(
            @Size(max = 50) String id,
            @NotBlank(message = "nome do item é obrigatório")
            @Size(max = 200, message = "nome do item pode ter no máximo 200 caracteres") String nome,
            @Size(max = 50, message = "quantidade do item pode ter no máximo 50 caracteres") String quantidade
    ) {
    }

    public record Insumo(
            @NotNull(message = "produtoId do insumo é obrigatório") UUID produtoId,
            @Size(max = 255) String nome,
            @Size(max = 30) String unidadeMedida,
            @NotNull(message = "quantidadeTotal do insumo é obrigatória")
            @PositiveOrZero(message = "quantidadeTotal do insumo não pode ser negativa")
            @DecimalMax(value = "999999.999", message = "quantidadeTotal do insumo passa do limite")
            BigDecimal quantidadeTotal
    ) {
    }
}
