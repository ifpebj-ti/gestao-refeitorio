package br.ifpe.gestaorefeitorio.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProdutoRequestDTO(
        @NotBlank(message = "nome é obrigatório")
        @Size(max = 255, message = "nome deve ter no máximo 255 caracteres")
        String nome,

        @NotBlank(message = "categoria é obrigatória")
        @Size(max = 100, message = "categoria deve ter no máximo 100 caracteres")
        String categoria,

        @NotBlank(message = "unidadeMedida é obrigatória")
        @Size(max = 20, message = "unidadeMedida deve ter no máximo 20 caracteres")
        String unidadeMedida,

        @Positive(message = "valorReferencia deve ser positivo")
        @DecimalMax(value = "9999999999.99", message = "valorReferencia pode ser no máximo 9999999999,99")
        BigDecimal valorReferencia
) {
}
