package br.ifpe.gestaorefeitorio.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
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

    // O mapa fica em memória: acima de 10 mil usuários, as janelas já encerradas são descartadas.
    @Test
    void deveDescartarJanelasEncerradasQuandoOMapaPassaDoLimite() {
        for (int i = 0; i <= 10_000; i++) {
            limite.registrar("usuario-" + i);
        }
        assertThat(janelas()).hasSize(10_001);

        agora.set(agora.get().plus(LimiteRequisicoesServiceImpl.JANELA));
        limite.registrar("novo");

        assertThat(janelas()).containsOnlyKeys("novo");
    }

    @SuppressWarnings("unchecked")
    private Map<String, ?> janelas() {
        return (Map<String, ?>) ReflectionTestUtils.getField(limite, "janelas");
    }
}
