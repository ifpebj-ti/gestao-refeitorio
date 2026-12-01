package br.ifpe.gestaorefeitorio.dto;

import br.ifpe.gestaorefeitorio.model.enums.OrigemMovimentacao;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record MovimentacaoRequestDTO(
        @NotNull(message = "produtoId é obrigatório")
        UUID produtoId,

        @NotNull(message = "localId é obrigatório")
        UUID localId,

        @NotNull(message = "quantidade é obrigatória")
        @Positive(message = "quantidade deve ser positiva")
        @DecimalMax(value = "999999999.999", message = "quantidade pode ser no máximo 999999999,999")
        BigDecimal quantidade,

        @NotNull(message = "data é obrigatória")
        LocalDate data,

        @NotNull(message = "origem é obrigatória")
        OrigemMovimentacao origem,

        @NotNull(message = "valor é obrigatório")
        @Positive(message = "valor deve ser positivo")
        @DecimalMax(value = "9999999999.99", message = "valor pode ser no máximo 9999999999,99")
        BigDecimal valor,

        // Opcional — nem todo produto tem controle de validade (Produto.controlaValidade).
        LocalDate dataValidade,

        // Opcional — nome do fornecedor/cooperativa informado no recebimento
        @Size(max = 150, message = "fornecedor deve ter no máximo 150 caracteres")
        String fornecedor,

        // Opcional — número do lote informado no recebimento (#247)
        @Size(max = 50, message = "lote deve ter no máximo 50 caracteres")
        String lote
) {
    public MovimentacaoRequestDTO(UUID produtoId, UUID localId, BigDecimal quantidade, LocalDate data, OrigemMovimentacao origem, BigDecimal valor, LocalDate dataValidade) {
        this(produtoId, localId, quantidade, data, origem, valor, dataValidade, null, null);
    }
}
