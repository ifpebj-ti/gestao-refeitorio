package br.ifpe.gestaorefeitorio.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.repository.TokenRevogadoRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Set<String> COOKIES_DE_AUTENTICACAO = Set.of("token", "jwt_token");

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final TokenRevogadoRepository tokenRevogadoRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String token = tokenDaRequisicao(request);
        JwtService.TokenJwt lido = token == null ? null : jwtService.ler(token).orElse(null);

        if (lido != null && !revogado(lido)) {
            usuarioRepository.findByEmail(lido.email())
                    .filter(Usuario::isAtivo)
                    // Contador diferente: as sessões do usuário foram encerradas depois que este token saiu (#460).
                    .filter(usuario -> usuario.getVersaoSessao() == lido.versaoSessao())
                    .ifPresent(usuario -> {
                        var authority = new SimpleGrantedAuthority("ROLE_" + usuario.getPerfil().name());
                        var auth = new UsernamePasswordAuthenticationToken(
                                usuario, null, List.of(authority));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    });
        }
        chain.doFilter(request, response);
    }

    // Logout desta sessão (#460). Token emitido antes da #460 não tem jti e não pode ser revogado sozinho.
    private boolean revogado(JwtService.TokenJwt lido) {
        return lido.jti() != null && tokenRevogadoRepository.existsById(lido.jti());
    }

    /** JWT da requisição: o cabeçalho Bearer tem prioridade sobre o cookie. Nulo se não houver nenhum. */
    public static String tokenDaRequisicao(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (COOKIES_DE_AUTENTICACAO.contains(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    static boolean possuiCookieDeAutenticacao(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        return cookies != null
                && Arrays.stream(cookies).anyMatch(cookie -> COOKIES_DE_AUTENTICACAO.contains(cookie.getName()));
    }
}
