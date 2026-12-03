package br.ifpe.gestaorefeitorio.security;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AutorizacaoAntecipadaInterceptorTest {

    // Arquivo estático e outros handlers que não são método de controller não têm @PreAuthorize para conferir.
    @Test
    void deveDeixarPassarHandlerQueNaoEMetodoDeController() {
        AutorizacaoAntecipadaInterceptor interceptor = new AutorizacaoAntecipadaInterceptor(mock(ApplicationContext.class));

        boolean segue = interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(),
                new ResourceHttpRequestHandler());

        assertThat(segue).isTrue();
    }
}
