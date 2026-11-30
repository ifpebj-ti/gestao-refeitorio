package br.ifpe.gestaorefeitorio.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

// Limites iguais aos do front (#450), para o que o formulário aceita a API também aceitar (#477).
public record CardapioRequestDTO(
        @NotBlank(message = "refeicao é obrigatória")
        @Size(max = 100, message = "refeicao pode ter no máximo 100 caracteres")
        String refeicao,

        @NotNull(message = "data é obrigatória")
        LocalDate data,

        @NotNull(message = "pessoasEstimadas é obrigatório")
        @Min(value = 1, message = "pessoasEstimadas deve ser de pelo menos 1")
        @Max(value = 10000, message = "pessoasEstimadas pode ser no máximo 10000")
        Integer pessoasEstimadas,

        @NotEmpty(message = "itens não pode ser vazio")
        @Size(max = 100, message = "itens pode ter no máximo 100 produtos")
        @Valid
        List<ItemCardapioRequestDTO> itens
) {
}
