package br.ifpe.gestaorefeitorio.dto;

import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

public record UsuarioResponseDTO(
        UUID id,
        String nome,
        String email,
        Perfil perfil,
        boolean ativo,
        Instant criadoEm,
        Instant primeiroAcessoEm,
        // Só informa se existe senha local (#367); o hash nunca sai da entidade.
        boolean possuiSenhaLocal,
        // GOOGLE ou LOCAL (#464): o front mostra as ações de senha só para conta LOCAL.
        ProvedorAutenticacao provedorAutenticacao,
        // Preenchido quando a conta foi anonimizada (#470): não pode mais ser editada nem reativada.
        Instant anonimizadoEm,
        // Só preenchido na resposta do cadastro (#208); nas demais operações fica fora do JSON.
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean conviteEnviado
) {
}
