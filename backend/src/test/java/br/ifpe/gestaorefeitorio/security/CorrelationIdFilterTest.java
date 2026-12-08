package br.ifpe.gestaorefeitorio.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filtro = new CorrelationIdFilter();

    private String filtrar(String recebido, AtomicReference<String> noLog) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/produtos");
        if (recebido != null) {
            request.addHeader(CorrelationIdFilter.HEADER, recebido);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, (req, res) -> noLog.set(MDC.get("correlation_id")));
        return response.getHeader(CorrelationIdFilter.HEADER);
    }

    @Test
    void deveReaproveitarOIdRecebidoQuandoValido() throws Exception {
        AtomicReference<String> noLog = new AtomicReference<>();

        String devolvido = filtrar("req-2026.12_abc", noLog);

        assertThat(devolvido).isEqualTo("req-2026.12_abc");
        assertThat(noLog.get()).isEqualTo("req-2026.12_abc");
        assertThat(MDC.get("correlation_id")).as("removido do MDC depois da requisição").isNull();
    }

    static Stream<String> idsInvalidos() {
        return Stream.of("curto", "id com espaco", "id\ninjetado-no-log", "x".repeat(129));
    }

    // ID ausente ou fora do formato (curto, longo ou com caracteres que quebrariam o log) é trocado por um UUID novo.
    @ParameterizedTest
    @NullSource
    @MethodSource("idsInvalidos")
    void deveGerarIdNovoQuandoAusenteOuInvalido(String recebido) throws Exception {
        AtomicReference<String> noLog = new AtomicReference<>();

        String devolvido = filtrar(recebido, noLog);

        assertThatNoException().isThrownBy(() -> UUID.fromString(devolvido));
        assertThat(noLog.get()).isEqualTo(devolvido);
    }
}
