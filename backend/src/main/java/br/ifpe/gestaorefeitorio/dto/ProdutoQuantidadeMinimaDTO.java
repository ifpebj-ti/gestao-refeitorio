package br.ifpe.gestaorefeitorio.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record ProdutoQuantidadeMinimaDTO(
        @NotNull(message = "quantidadeMinima é obrigatória")
        @PositiveOrZero(message = "quantidadeMinima não pode ser negativa")
        @DecimalMax(value = "999999999.999", message = "quantidadeMinima pode ser no máximo 999999999,999")
        BigDecimal quantidadeMinima
) {
}
