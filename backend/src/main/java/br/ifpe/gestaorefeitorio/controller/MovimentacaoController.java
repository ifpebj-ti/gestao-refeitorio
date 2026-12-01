package br.ifpe.gestaorefeitorio.controller;

import org.springframework.data.domain.Sort;
import java.util.Map;
import br.ifpe.gestaorefeitorio.dto.MovimentacaoFotoResponseDTO;
import br.ifpe.gestaorefeitorio.dto.MovimentacaoRequestDTO;
import br.ifpe.gestaorefeitorio.dto.MovimentacaoResponseDTO;
import br.ifpe.gestaorefeitorio.dto.MovimentacaoSaidaRequestDTO;
import br.ifpe.gestaorefeitorio.model.MovimentacaoFoto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.service.MovimentacaoFotoService;
import br.ifpe.gestaorefeitorio.service.MovimentacaoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

import java.util.UUID;

@RestController
@RequestMapping("/api/movimentacoes")
@RequiredArgsConstructor
public class MovimentacaoController {

    private final MovimentacaoService movimentacaoService;
    private final MovimentacaoFotoService movimentacaoFotoService;

    // Recebimento de mercadoria é conferido só pela nutricionista (#202); ADMIN é perfil técnico e não opera estoque.
    @PostMapping("/entrada")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public ResponseEntity<MovimentacaoResponseDTO> registrarEntrada(
            @Valid @RequestBody MovimentacaoRequestDTO request,
            @AuthenticationPrincipal Usuario responsavel) {
        return ResponseEntity.status(HttpStatus.CREATED).body(movimentacaoService.registrarEntrada(request, responsavel));
    }

    // Bloqueio de saldo negativo ainda não implementado — US12/#30, issue própria.
    @PostMapping("/saida")
    @PreAuthorize("hasAnyRole('COZINHA', 'NUTRICIONISTA')")
    public ResponseEntity<MovimentacaoResponseDTO> registrarSaida(
            @Valid @RequestBody MovimentacaoSaidaRequestDTO request,
            @AuthenticationPrincipal Usuario responsavel) {
        return ResponseEntity.status(HttpStatus.CREATED).body(movimentacaoService.registrarSaida(request, responsavel));
    }

    // Anexar foto é sempre opcional (US08/#88) — não faz parte do registro da entrada.
    @PostMapping(value = "/{id}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('COZINHA', 'NUTRICIONISTA')")
    public ResponseEntity<MovimentacaoFotoResponseDTO> anexarFoto(
            @PathVariable UUID id,
            @RequestParam("arquivo") MultipartFile arquivo,
            @AuthenticationPrincipal Usuario responsavel) {
        return ResponseEntity.status(HttpStatus.CREATED).body(movimentacaoFotoService.anexar(id, arquivo, responsavel));
    }

    // ADMIN não opera estoque (#474); a regra de posse para a COZINHA fica no service.
    @GetMapping("/{id}/foto")
    @PreAuthorize("hasAnyRole('COZINHA', 'NUTRICIONISTA')")
    public ResponseEntity<byte[]> buscarFoto(@PathVariable UUID id, @AuthenticationPrincipal Usuario usuario) {
        MovimentacaoFoto foto = movimentacaoFotoService.buscarPorMovimentacao(id, usuario);
        String nomeArquivo = "movimentacao-" + id + "-foto." + Downloads.extensao(foto.getContentType());
        return Downloads.inline(foto.getConteudo(), MediaType.parseMediaType(foto.getContentType()), nomeArquivo);
    }



    // Histórico completo também para a COZINHA (#474): a tela de consumo calcula a validade dos lotes (FEFO)
    // a partir das entradas, que são registradas pela NUTRICIONISTA. O ADMIN não opera estoque.
    @GetMapping
    @PreAuthorize("hasAnyRole('COZINHA', 'NUTRICIONISTA')")
    // Sem page/size, o histórico inteiro, como antes: a validade dos lotes usa todas as entradas (#487).
    public ResponseEntity<Object> listarHistorico(@RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort) {
        return ResponseEntity.ok(Paginacao.ler(page, size, sort,
                        Map.of("data", "data", "tipo", "tipo", "quantidade", "quantidade"),
                        Sort.by(Sort.Direction.DESC, "data", "criadoEm"))
                .<Object>map(movimentacaoService::listarHistorico)
                .orElseGet(movimentacaoService::listarHistorico));
    }



}
