package br.ifpe.gestaorefeitorio.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ProducaoInternaRequestDTO(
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

        @NotBlank(message = "setorOrigem é obrigatório")
        @Size(max = 150, message = "setorOrigem deve ter no máximo 150 caracteres")
        String setorOrigem,

        @NotBlank(message = "responsavelSetor é obrigatório")
        @Size(max = 150, message = "responsavelSetor deve ter no máximo 150 caracteres")
        String responsavelSetor
) {
}
