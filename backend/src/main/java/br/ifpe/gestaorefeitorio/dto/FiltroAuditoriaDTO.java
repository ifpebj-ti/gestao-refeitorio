package br.ifpe.gestaorefeitorio.dto;

import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;

import java.time.LocalDate;
import java.util.UUID;

/** Filtros opcionais da consulta da trilha de auditoria; os nulos não restringem. */
public record FiltroAuditoriaDTO(
        LocalDate dataInicio,
        LocalDate dataFim,
        AcaoAuditoria acao,
        UUID atorId,
        UUID alvoId
) {
}
