package br.ifpe.gestaorefeitorio.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/** De onde o JwtAuthFilter lê o JWT: cabeçalho Bearer primeiro, depois o cookie HttpOnly. */
class JwtAuthFilterTokenTest {

    // Credencial fictícia: o teste só precisa de um esquema diferente de Bearer.
    private static final String CABECALHO_BASIC =
            "Basic " + Base64.getEncoder().encodeToString("usuario:senha".getBytes(StandardCharsets.UTF_8));

    private static MockHttpServletRequest requisicao(String authorization, Cookie... cookies) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/produtos");
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        if (cookies.length > 0) {
            request.setCookies(cookies);
        }
        return request;
    }

    @Test
    void cabecalhoBearerTemPrioridadeSobreOCookie() {
        assertThat(JwtAuthFilter.tokenDaRequisicao(
                requisicao("Bearer do-cabecalho", new Cookie(CookieAutenticacao.NOME, "do-cookie"))))
                .isEqualTo("do-cabecalho");
    }

    // Outro esquema (Basic, por exemplo) não é JWT: vale o cookie, se houver.
    @Test
    void cabecalhoQueNaoEBearerUsaOCookie() {
        assertThat(JwtAuthFilter.tokenDaRequisicao(
                requisicao(CABECALHO_BASIC, new Cookie("outro", "x"),
                        new Cookie(CookieAutenticacao.NOME, "do-cookie"))))
                .isEqualTo("do-cookie");
    }

    @Test
    void semCabecalhoNemCookieDeAutenticacaoNaoHaToken() {
        assertThat(JwtAuthFilter.tokenDaRequisicao(requisicao(null))).isNull();
        assertThat(JwtAuthFilter.tokenDaRequisicao(requisicao(null, new Cookie("outro", "x")))).isNull();
        assertThat(JwtAuthFilter.possuiCookieDeAutenticacao(requisicao(null))).isFalse();
    }
}
