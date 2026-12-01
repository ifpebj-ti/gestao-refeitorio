package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.service.LimiteRequisicoesService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

/**
 * Limite de requisições por usuário autenticado (#487): acima dele, 429 com {@code Retry-After}.
 * Requisições sem login (login, logout, health, mural das TVs) não contam: o login já tem o bloqueio de
 * tentativas próprio, e sem usuário não há chave para o limite. Não é um @Component, pelo mesmo motivo do
 * {@link CsrfCookieFilter}: o Spring Boot o registraria também como filtro do servlet.
 */
class LimiteRequisicoesFilter extends OncePerRequestFilter {

    private final LimiteRequisicoesService limiteRequisicoesService;
    private final RespostaErroJson respostaErroJson;

    LimiteRequisicoesFilter(LimiteRequisicoesService limiteRequisicoesService, RespostaErroJson respostaErroJson) {
        this.limiteRequisicoesService = limiteRequisicoesService;
        this.respostaErroJson = respostaErroJson;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof Usuario usuario) {
            Optional<Duration> espera = limiteRequisicoesService.registrar(usuario.getEmail());
            if (espera.isPresent()) {
                // Arredonda para cima: Retry-After é em segundos inteiros, e 0 faria o cliente tentar de novo na hora.
                long segundos = Math.max(1, (espera.get().toMillis() + 999) / 1000);
                response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(segundos));
                respostaErroJson.escrever(response, 429,
                        "Muitas requisições em pouco tempo. Tente de novo em " + segundos + " segundos.");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
