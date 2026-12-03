package br.ifpe.gestaorefeitorio.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DefaultCsrfToken;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** O /api/auth/me só grava o cookie XSRF-TOKEN para quem está autenticado de verdade (#488). */
class CsrfCookieFilterTest {

    private final CsrfTokenRepository repositorio = mock(CsrfTokenRepository.class);
    private final CsrfCookieFilter filtro = new CsrfCookieFilter(repositorio);

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    private void restaurarSessao(Authentication autenticacao) throws Exception {
        SecurityContextHolder.getContext().setAuthentication(autenticacao);
        filtro.doFilter(new MockHttpServletRequest("GET", "/api/auth/me"), new MockHttpServletResponse(),
                (req, res) -> { });
    }

    @Test
    void naoDeveGravarCookieSemAutenticacao() throws Exception {
        restaurarSessao(null);
        restaurarSessao(new AnonymousAuthenticationToken("chave", "anonimo",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        restaurarSessao(UsernamePasswordAuthenticationToken.unauthenticated("alguem", null));

        verify(repositorio, never()).saveToken(any(), any(), any());
    }

    @Test
    void deveRegravarOTokenAtualQuandoAutenticado() throws Exception {
        CsrfToken atual = new DefaultCsrfToken("X-XSRF-TOKEN", "_csrf", "valor-atual");
        when(repositorio.loadToken(any())).thenReturn(atual);

        restaurarSessao(new TestingAuthenticationToken("usuario", null, "ROLE_NUTRICIONISTA"));

        verify(repositorio).saveToken(eq(atual), any(), any());
        verify(repositorio, never()).generateToken(any());
    }
}
