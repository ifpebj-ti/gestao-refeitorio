package br.ifpe.gestaorefeitorio.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record ItemCardapioRequestDTO(
        @NotNull(message = "produtoId é obrigatório")
        UUID produtoId,

        // Até 3 casas decimais: a coluna é NUMERIC(12,3) e arredondaria a quarta casa sem avisar (#477).
        @NotNull(message = "quantidadePorPessoa é obrigatória")
        @DecimalMin(value = "0.001", message = "quantidadePorPessoa deve ser de pelo menos 0,001")
        @DecimalMax(value = "100", message = "quantidadePorPessoa pode ser no máximo 100")
        @Digits(integer = 3, fraction = 3, message = "quantidadePorPessoa aceita no máximo 3 casas decimais")
        BigDecimal quantidadePorPessoa
) {
}
