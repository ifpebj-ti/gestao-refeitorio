package br.ifpe.gestaorefeitorio.dto;

import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro da trilha de auditoria (#470). Os nomes são lidos na hora da consulta, a partir dos IDs: a trilha
 * não guarda dado pessoal, e uma conta anonimizada aparece com o nome já substituído.
 */
public record RegistroAuditoriaDTO(
        UUID id,
        Instant ocorridoEm,
        AcaoAuditoria acao,
        UUID atorId,
        String atorNome,
        String alvoTipo,
        UUID alvoId,
        String alvoNome,
        String detalhe
) {
}
