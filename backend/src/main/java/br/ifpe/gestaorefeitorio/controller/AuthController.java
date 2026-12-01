package br.ifpe.gestaorefeitorio.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.ifpe.gestaorefeitorio.dto.AuthResponseDTO;
import br.ifpe.gestaorefeitorio.dto.GoogleLoginRequestDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioAutenticadoDTO;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.security.CookieAutenticacao;
import br.ifpe.gestaorefeitorio.security.JwtAuthFilter;
import br.ifpe.gestaorefeitorio.service.AuthService;
import br.ifpe.gestaorefeitorio.service.SessaoService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final CookieAutenticacao cookieAutenticacao;
    private final SessaoService sessaoService;

    @PostMapping("/google")
    public ResponseEntity<AuthResponseDTO> loginComGoogle(
            @Valid @RequestBody GoogleLoginRequestDTO request,
            HttpServletResponse response) {
        AuthResponseDTO auth = authService.autenticarComGoogle(request.idToken());
        cookieAutenticacao.gravar(response, auth.token(), auth.perfil());
        return ResponseEntity.ok(auth);
    }

    // Público e sem CSRF, como antes: sair nunca pode falhar. Além de apagar o cookie, revoga o token
    // desta sessão (#460), que deixaria de funcionar só quando expirasse.
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        sessaoService.encerrar(JwtAuthFilter.tokenDaRequisicao(request));
        cookieAutenticacao.remover(response);
        return ResponseEntity.noContent().build();
    }

    // Qualquer perfil autenticado pode consultar os próprios dados (RBAC no frontend).
    @GetMapping("/me")
    public ResponseEntity<UsuarioAutenticadoDTO> me(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(authService.usuarioAutenticado(usuario));
    }
}
