package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.service.MonitoramentoLeituraService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class MonitoramentoLeituraFilterTest {

    private final MonitoramentoLeituraService monitoramento = mock(MonitoramentoLeituraService.class);
    private final MonitoramentoLeituraFilter filtro = new MonitoramentoLeituraFilter(monitoramento);
    private final Usuario usuario = new Usuario();

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(Object principal) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(principal, null));
    }

    private MockHttpServletRequest leitura(String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/produtos");
        request.setRemoteAddr("172.18.0.5");
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    @Test
    void deveUsarOPrimeiroEnderecoDoXForwardedForComoOrigem() throws Exception {
        usuario.setId(UUID.randomUUID());
        autenticar(usuario);

        filtro.doFilter(leitura(" 200.10.20.30 , 172.18.0.5"), new MockHttpServletResponse(), (req, res) -> { });

        verify(monitoramento).registrar(eq(usuario.getId().toString()), eq("200.10.20.30"), eq("/api/produtos"),
                any(), anyInt(), any());
    }

    @Test
    void deveUsarOEnderecoDaConexaoQuandoXForwardedForVazio() throws Exception {
        usuario.setId(UUID.randomUUID());
        autenticar(usuario);

        filtro.doFilter(leitura("  "), new MockHttpServletResponse(), (req, res) -> { });

        verify(monitoramento).registrar(any(), eq("172.18.0.5"), any(), any(), anyInt(), any());
    }

    @Test
    void naoDeveRegistrarSemUsuarioDaAplicacaoAutenticado() throws Exception {
        filtro.doFilter(leitura(null), new MockHttpServletResponse(), (req, res) -> { });
        autenticar("principal-que-nao-e-usuario");
        filtro.doFilter(leitura(null), new MockHttpServletResponse(), (req, res) -> { });

        verifyNoInteractions(monitoramento);
    }
}
