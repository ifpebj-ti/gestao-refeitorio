package br.ifpe.gestaorefeitorio.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** Envelope das listagens paginadas (#487); o contrato com o front está na issue #453. */
public record PaginaDTO<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PaginaDTO<T> de(Page<T> pagina) {
        return new PaginaDTO<>(pagina.getContent(), pagina.getNumber(), pagina.getSize(),
                pagina.getTotalElements(), pagina.getTotalPages());
    }
}
