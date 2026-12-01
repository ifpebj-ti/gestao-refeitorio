package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.dto.CardapioSemanalDTO;
import br.ifpe.gestaorefeitorio.dto.CardapioSemanalMuralDTO;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.service.CardapioSemanalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Substitui a rota local /api/cardapio-semanal do Next.js (#508). Sem grade salva, as leituras respondem 204.
@RestController
@RequestMapping("/api/cardapio-semanal")
@RequiredArgsConstructor
public class CardapioSemanalController {

    private final CardapioSemanalService cardapioSemanalService;

    @PutMapping
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public CardapioSemanalDTO salvar(@Valid @RequestBody CardapioSemanalDTO grade,
                                     @AuthenticationPrincipal Usuario responsavel) {
        return cardapioSemanalService.salvar(grade, responsavel);
    }

    // Grade completa: a tela de consumo usa os insumos planejados. O ADMIN não opera cozinha.
    @GetMapping
    @PreAuthorize("hasAnyRole('NUTRICIONISTA', 'COZINHA')")
    public ResponseEntity<CardapioSemanalDTO> buscar() {
        return cardapioSemanalService.buscar()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    // Público (liberado no SecurityConfig): as TVs ficam ligadas sem login.
    @GetMapping("/mural")
    public ResponseEntity<CardapioSemanalMuralDTO> buscarMural() {
        return cardapioSemanalService.buscarMural()
                .map(mural -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(mural))
                .orElseGet(() -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }
}
