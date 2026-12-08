package br.ifpe.gestaorefeitorio.controller;

import org.springframework.data.domain.Sort;
import java.util.Map;
import br.ifpe.gestaorefeitorio.dto.NotaCancelamentoRequestDTO;
import br.ifpe.gestaorefeitorio.dto.NotaDocumentoResponseDTO;
import br.ifpe.gestaorefeitorio.dto.NotaEntradaDTO;
import br.ifpe.gestaorefeitorio.dto.NotaLocalRequestDTO;
import br.ifpe.gestaorefeitorio.dto.NotaRequestDTO;
import br.ifpe.gestaorefeitorio.dto.NotaResponseDTO;
import br.ifpe.gestaorefeitorio.dto.NotaResumoDTO;
import br.ifpe.gestaorefeitorio.model.NotaDocumento;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.StatusNota;
import br.ifpe.gestaorefeitorio.model.enums.TipoNota;
import br.ifpe.gestaorefeitorio.service.NotaDocumentoService;
import br.ifpe.gestaorefeitorio.service.NotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notas")
@RequiredArgsConstructor
public class NotaController {

    private final NotaService notaService;
    private final NotaDocumentoService notaDocumentoService;

    // Anexar o documento é opcional (US28/#290); o nome do arquivo enviado nunca é usado.
    @PostMapping(value = "/{id}/documento", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public ResponseEntity<NotaDocumentoResponseDTO> anexarDocumento(
            @PathVariable UUID id,
            @RequestParam("arquivo") MultipartFile arquivo,
            @AuthenticationPrincipal Usuario responsavel) {
        return ResponseEntity.status(HttpStatus.CREATED).body(notaDocumentoService.anexar(id, arquivo, responsavel));
    }

    @GetMapping("/{id}/documento")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public ResponseEntity<byte[]> buscarDocumento(@PathVariable UUID id) {
        NotaDocumento documento = notaDocumentoService.buscarPorNota(id);
        String nomeArquivo = "nota-" + id + "." + Downloads.extensao(documento.getContentType());
        return Downloads.inline(documento.getConteudo(), MediaType.parseMediaType(documento.getContentType()),
                nomeArquivo);
    }

    // Só a NUTRICIONISTA registra entrada (#202), então só ela registra a nota que comprova a entrada.
    @PostMapping
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public ResponseEntity<NotaResponseDTO> registrar(
            @Valid @RequestBody NotaRequestDTO request,
            @AuthenticationPrincipal Usuario registradoPor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(notaService.registrar(request, registradoPor));
    }

    // Comprovante emitido pela cozinha para entregas sem documento próprio (US33/#293); o número é gerado.
    @PostMapping("/locais")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public ResponseEntity<NotaResponseDTO> emitirLocal(
            @Valid @RequestBody NotaLocalRequestDTO request,
            @AuthenticationPrincipal Usuario emitidoPor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(notaService.emitirLocal(request, emitidoPor));
    }

    // Correção de nota PENDENTE (#289); a lista de entradas enviada substitui os vínculos atuais.
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public NotaResponseDTO editar(
            @PathVariable UUID id,
            @Valid @RequestBody NotaRequestDTO request,
            @AuthenticationPrincipal Usuario editadoPor) {
        return notaService.editar(id, request, editadoPor);
    }

    // Conferência da nota pela nutricionista (US29/#291): só PENDENTE → VALIDADA.
    @PatchMapping("/{id}/validar")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public NotaResponseDTO validar(@PathVariable UUID id, @AuthenticationPrincipal Usuario decidiuPor) {
        return notaService.validar(id, decidiuPor);
    }

    // Só PENDENTE → CANCELADA, com justificativa; as entradas vinculadas não são estornadas.
    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public NotaResponseDTO cancelar(
            @PathVariable UUID id,
            @Valid @RequestBody NotaCancelamentoRequestDTO request,
            @AuthenticationPrincipal Usuario decidiuPor) {
        return notaService.cancelar(id, request, decidiuPor);
    }

    // Acompanhamento das notas, sobretudo as PENDENTES (US30/#292); filtros opcionais, combinados com E.
    @GetMapping
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public Object listar(
            @RequestParam(required = false) StatusNota status,
            @RequestParam(required = false) TipoNota tipo,
            @RequestParam(required = false) UUID remetenteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort) {
        return Paginacao.ler(page, size, sort, Map.of("data", "data", "numero", "numero", "status", "status"),
                        Sort.by("data"))
                .<Object>map(paginacao -> notaService.listar(status, tipo, remetenteId, dataInicio, dataFim, paginacao))
                .orElseGet(() -> notaService.listar(status, tipo, remetenteId, dataInicio, dataFim));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public NotaResponseDTO buscar(@PathVariable UUID id) {
        return notaService.buscarPorId(id);
    }

    // Entradas ainda sem nota, para o front montar uma nota com várias entradas (#288).
    @GetMapping("/entradas-disponiveis")
    @PreAuthorize("hasRole('NUTRICIONISTA')")
    public List<NotaEntradaDTO> listarEntradasDisponiveis(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) UUID produtoId,
            @RequestParam(required = false) String fornecedor) {
        return notaService.listarEntradasDisponiveis(dataInicio, dataFim, produtoId, fornecedor);
    }
}
