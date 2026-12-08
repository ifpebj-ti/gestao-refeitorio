package br.ifpe.gestaorefeitorio.controller;

import org.springframework.data.domain.Sort;
import java.util.Map;
import br.ifpe.gestaorefeitorio.dto.UsuarioEdicaoDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioResponseDTO;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioController {

    private final UsuarioService usuarioService;

    @PostMapping
    public ResponseEntity<UsuarioResponseDTO> cadastrar(@Valid @RequestBody UsuarioRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.cadastrar(request));
    }

    private static final Map<String, String> ORDENACAO_USUARIOS =
            Map.of("nome", "nome", "email", "email", "perfil", "perfil", "criadoEm", "criadoEm");

    // Sem page/size, a lista inteira, como antes; com eles, a página no envelope PaginaDTO (#487).
    @GetMapping
    public Object listar(@RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort) {
        return Paginacao.ler(page, size, sort, ORDENACAO_USUARIOS, Sort.by("nome"))
                .<Object>map(usuarioService::listar)
                .orElseGet(usuarioService::listarTodos);
    }

    @GetMapping("/{id}")
    public UsuarioResponseDTO buscar(@PathVariable UUID id) {
        return usuarioService.buscarPorId(id);
    }

    @PatchMapping("/{id}")
    public UsuarioResponseDTO editar(@PathVariable UUID id, @Valid @RequestBody UsuarioEdicaoDTO request,
                                     @AuthenticationPrincipal Usuario adminAutenticado) {
        return usuarioService.editar(id, request, adminAutenticado);
    }

    @PatchMapping("/{id}/desativar")
    public UsuarioResponseDTO desativar(@PathVariable UUID id,
                                        @RequestParam(defaultValue = "false") boolean confirmacao,
                                        @AuthenticationPrincipal Usuario adminAutenticado) {
        return usuarioService.desativar(id, adminAutenticado, confirmacao);
    }

    @PatchMapping("/{id}/reativar")
    public UsuarioResponseDTO reativar(@PathVariable UUID id, @AuthenticationPrincipal Usuario adminAutenticado) {
        return usuarioService.reativar(id, adminAutenticado);
    }

    // Sem corpo (#463): a senha nova é gerada pelo sistema e vai só para o e-mail do usuário.
    // Um corpo enviado por um cliente antigo é ignorado.
    @PutMapping("/{id}/senha")
    public ResponseEntity<Void> redefinirSenha(@PathVariable UUID id,
                                               @AuthenticationPrincipal Usuario adminAutenticado) {
        usuarioService.redefinirSenha(id, adminAutenticado);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/senha")
    public ResponseEntity<Void> removerSenha(@PathVariable UUID id,
                                             @RequestParam(defaultValue = "false") boolean confirmacao,
                                             @AuthenticationPrincipal Usuario adminAutenticado) {
        usuarioService.removerSenha(id, adminAutenticado, confirmacao);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/convite")
    public ResponseEntity<Void> reenviarConvite(@PathVariable UUID id) {
        usuarioService.reenviarConvite(id);
        return ResponseEntity.noContent().build();
    }

    // Só conta desativada; não tem volta (#470).
    @PostMapping("/{id}/anonimizar")
    public UsuarioResponseDTO anonimizar(@PathVariable UUID id, @AuthenticationPrincipal Usuario adminAutenticado) {
        return usuarioService.anonimizar(id, adminAutenticado);
    }
}
