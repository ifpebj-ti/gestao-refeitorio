package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Cookie HttpOnly "token" com o JWT, gravado nos dois logins (Google e local) e apagado no logout. É o único
 * cookie aceito como sessão: o nome legado "jwt_token" deixou de valer (#461).
 */
@Component
public class CookieAutenticacao {

    public static final String NOME = "token";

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
        ResponseCookie cookie = ResponseCookie.from(NOME, valor)
                .httpOnly(true)
                .secure(cookieSeguro)
                .path("/")
                // Strict (#461): o navegador não envia o JWT em nenhuma requisição vinda de outro site. Abrir uma
                // tela por link externo continua funcionando porque o middleware do front aceita o auth_session.
                .sameSite("Strict")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
