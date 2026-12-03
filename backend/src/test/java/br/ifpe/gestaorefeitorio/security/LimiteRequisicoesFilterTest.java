package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.service.LimiteRequisicoesService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/** O limite é por usuário da aplicação (#487): sem ele, a requisição segue sem contar. */
class LimiteRequisicoesFilterTest {

    private final LimiteRequisicoesService limite = mock(LimiteRequisicoesService.class);
    private final RespostaErroJson respostaErroJson = mock(RespostaErroJson.class);
    private final LimiteRequisicoesFilter filtro = new LimiteRequisicoesFilter(limite, respostaErroJson);

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deveSeguirSemContarQuandoNaoHaUsuarioDaAplicacao() throws Exception {
        AtomicInteger seguiu = new AtomicInteger();

        filtro.doFilter(new MockHttpServletRequest("GET", "/actuator/health"), new MockHttpServletResponse(),
                (req, res) -> seguiu.incrementAndGet());
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("outro-principal", null));
        filtro.doFilter(new MockHttpServletRequest("GET", "/api/produtos"), new MockHttpServletResponse(),
                (req, res) -> seguiu.incrementAndGet());

        assertThat(seguiu).hasValue(2);
        verifyNoInteractions(limite, respostaErroJson);
    }
}
