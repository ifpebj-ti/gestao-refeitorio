package br.ifpe.gestaorefeitorio.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class LimiteRequisicoesServiceImplTest {

    private final AtomicReference<Instant> agora = new AtomicReference<>(Instant.parse("2026-11-29T10:00:00Z"));

    // Relógio que o teste avança à mão.
    private final Clock relogio = new Clock() {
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

    private final LimiteRequisicoesServiceImpl limite = new LimiteRequisicoesServiceImpl(relogio, 3);

    @Test
    void deveRecusarAcimaDoLimiteEInformarQuantoFaltaParaAJanelaVirar() {
        assertThat(limite.registrar("ana")).isEmpty();
        agora.set(agora.get().plusSeconds(15));
        assertThat(limite.registrar("ana")).isEmpty();
        assertThat(limite.registrar("ana")).isEmpty();

        assertThat(limite.registrar("ana")).contains(Duration.ofSeconds(45));
    }

    @Test
    void deveLiberarDeNovoQuandoAJanelaVira() {
        for (int i = 0; i < 4; i++) {
            limite.registrar("ana");
        }
        agora.set(agora.get().plus(LimiteRequisicoesServiceImpl.JANELA));

        assertThat(limite.registrar("ana")).isEmpty();
    }

    @Test
    void cadaUsuarioTemSeuProprioLimite() {
        for (int i = 0; i < 4; i++) {
            limite.registrar("ana");
        }

        assertThat(limite.registrar("bia")).isEmpty();
        assertThat(limite.registrar("ana")).isPresent();
    }
}
