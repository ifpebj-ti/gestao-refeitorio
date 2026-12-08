package br.ifpe.gestaorefeitorio.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class MonitoramentoLeituraServiceImplTest {
    @Test
    void cenarioSimuladoDeExfiltracaoGeraAlertasDeVolumeEEnumeracao() {
        var metrics = new SimpleMeterRegistry();
        var service = new MonitoramentoLeituraServiceImpl(
                Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC),
                metrics, 60, 3, 2, "SOC");

        service.registrar("usuario-1", "10.0.0.1", "/api/produtos/{id}", "a", 200, "corr-0001");
        service.registrar("usuario-1", "10.0.0.1", "/api/produtos/{id}", "b", 200, "corr-0002");
        service.registrar("usuario-1", "10.0.0.1", "/api/produtos/{id}", "c", 200, "corr-0003");
        service.registrar("usuario-1", "10.0.0.1", "/api/produtos/{id}", "d", 200, "corr-0004");

        assertThat(metrics.get("security.read.anomalies").tag("reason", "volume").counter().count()).isEqualTo(1);
        assertThat(metrics.get("security.read.anomalies").tag("reason", "enumeracao").counter().count()).isEqualTo(1);
    }

    @Test
    void deveAlertarUmaVezSoPorJanelaMesmoComMaisLeiturasAcimaDoLimite() {
        var metrics = new SimpleMeterRegistry();
        var service = new MonitoramentoLeituraServiceImpl(
                Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC),
                metrics, 60, 3, 100, "SOC");

        for (int i = 0; i < 6; i++) {
            service.registrar("usuario-1", "10.0.0.1", "/api/produtos", null, 200, "corr-000" + i);
        }

        assertThat(metrics.get("security.read.anomalies").tag("reason", "volume").counter().count()).isEqualTo(1);
    }

    // Acima de 10 mil janelas em memória, as de antes da janela anterior são descartadas.
    @Test
    void deveDescartarJanelasAntigasQuandoOMapaPassaDoLimite() {
        AtomicReference<Instant> agora = new AtomicReference<>(Instant.parse("2026-11-30T12:00:00Z"));
        var service = new MonitoramentoLeituraServiceImpl(relogio(agora), new SimpleMeterRegistry(),
                60, 1_000, 1_000, "SOC");
        for (int i = 0; i <= 10_000; i++) {
            service.registrar("usuario-" + i, "10.0.0.1", "/api/produtos", null, 200, "corr");
        }

        agora.set(agora.get().plusSeconds(60));
        service.registrar("recente", "10.0.0.1", "/api/produtos", null, 200, "corr");
        assertThat(janelas(service)).as("janela anterior ainda fica").hasSize(10_002);

        agora.set(agora.get().plusSeconds(60));
        service.registrar("atual", "10.0.0.1", "/api/produtos", null, 200, "corr");
        assertThat(janelas(service)).hasSize(2);
    }

    private static Map<?, ?> janelas(MonitoramentoLeituraServiceImpl service) {
        return (Map<?, ?>) ReflectionTestUtils.getField(service, "janelas");
    }

    private static Clock relogio(AtomicReference<Instant> agora) {
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return agora.get();
            }
        };
    }
}
