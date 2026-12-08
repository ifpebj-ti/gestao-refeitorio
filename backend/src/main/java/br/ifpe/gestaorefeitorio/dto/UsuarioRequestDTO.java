package br.ifpe.gestaorefeitorio.dto;

import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UsuarioRequestDTO(
        @NotBlank(message = "nome é obrigatório")
        @Size(max = 255, message = "nome deve ter no máximo 255 caracteres")
        String nome,

        @NotBlank(message = "email é obrigatório")
        @Email(message = "email deve ter um formato válido")
        @Size(max = 255, message = "email deve ter no máximo 255 caracteres")
        String email,

        @NotNull(message = "perfil é obrigatório")
        Perfil perfil,

        // Opcional (#464): sem o campo, a conta entra pelo Google, como antes.
        ProvedorAutenticacao provedorAutenticacao
) {
    /** Construtor do formato antigo, sem provedor: a conta é do Google. */
    public UsuarioRequestDTO(String nome, String email, Perfil perfil) {
        this(nome, email, perfil, null);
    }
}
