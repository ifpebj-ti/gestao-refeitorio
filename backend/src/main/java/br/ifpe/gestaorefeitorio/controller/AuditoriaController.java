package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.dto.FiltroAuditoriaDTO;
import br.ifpe.gestaorefeitorio.dto.PaginaDTO;
import br.ifpe.gestaorefeitorio.dto.RegistroAuditoriaDTO;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import br.ifpe.gestaorefeitorio.service.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auditoria")
@RequiredArgsConstructor
public class AuditoriaController {

    private static final Sort MAIS_RECENTES_PRIMEIRO = Sort.by(Sort.Direction.DESC, "ocorridoEm");

    private final AuditoriaService auditoriaService;

    // Só o ADMIN, que administra as contas (#470). Sempre paginada: a trilha só cresce.
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PaginaDTO<RegistroAuditoriaDTO> consultar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) AcaoAuditoria acao,
            @RequestParam(required = false) UUID atorId,
            @RequestParam(required = false) UUID alvoId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort) {
        // Com a página 0 como padrão, o Paginacao sempre devolve uma página, e o sort vale mesmo sem page e size.
        Pageable paginacao = Paginacao.ler(page == null ? 0 : page, size, sort,
                        Map.of("ocorridoEm", "ocorridoEm"), MAIS_RECENTES_PRIMEIRO)
                .orElseThrow();
        return auditoriaService.consultar(new FiltroAuditoriaDTO(dataInicio, dataFim, acao, atorId, alvoId), paginacao);
    }
}
