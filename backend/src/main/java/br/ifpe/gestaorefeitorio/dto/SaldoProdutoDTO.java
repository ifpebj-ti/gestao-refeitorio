package br.ifpe.gestaorefeitorio.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record SaldoProdutoDTO(
        UUID produtoId,
        BigDecimal saldo
) {
}
