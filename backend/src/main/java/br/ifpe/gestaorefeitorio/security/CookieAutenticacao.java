package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Cookie HttpOnly "token" com o JWT, gravado nos dois logins (Google e local) e apagado no logout. */
@Component
public class CookieAutenticacao {

    private final boolean cookieSeguro;
    private final JwtService jwtService;

    public CookieAutenticacao(@Value("${app.cookie-seguro:false}") boolean cookieSeguro, JwtService jwtService) {
        this.cookieSeguro = cookieSeguro;
        this.jwtService = jwtService;
    }

    // Mesma duração do token do perfil (#460): antes era 8h fixas, e o JWT da cozinha valia 72h.
    public void gravar(HttpServletResponse response, String jwt, Perfil perfil) {
        adicionar(response, jwt, jwtService.validadePara(perfil.name()));
    }

    public void remover(HttpServletResponse response) {
        adicionar(response, "", Duration.ZERO);
    }

    private void adicionar(HttpServletResponse response, String valor, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from("token", valor)
                .httpOnly(true)
                .secure(cookieSeguro)
                .path("/")
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
