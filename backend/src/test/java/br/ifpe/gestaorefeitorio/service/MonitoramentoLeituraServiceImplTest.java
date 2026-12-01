package br.ifpe.gestaorefeitorio.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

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
}
