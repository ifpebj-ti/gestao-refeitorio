package br.ifpe.gestaorefeitorio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProdutoUnidadeMedidaDTO(
        @NotBlank(message = "unidadeMedida é obrigatória")
        @Size(max = 20, message = "unidadeMedida deve ter no máximo 20 caracteres")
        String unidadeMedida
) {
}
