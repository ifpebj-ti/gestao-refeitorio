package br.ifpe.gestaorefeitorio.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

public record ProdutoValorReferenciaDTO(
        @DecimalMin(value = "0.01", message = "valorReferencia deve ser maior que zero")
        @DecimalMax(value = "9999999999.99", message = "valorReferencia pode ser no máximo 9999999999,99")
        BigDecimal valorReferencia
) {
}
