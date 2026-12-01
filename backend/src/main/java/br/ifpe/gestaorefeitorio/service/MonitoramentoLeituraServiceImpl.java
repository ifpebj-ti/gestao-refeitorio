package br.ifpe.gestaorefeitorio.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class MonitoramentoLeituraServiceImpl implements MonitoramentoLeituraService {
    private static final Logger LOG = LoggerFactory.getLogger(MonitoramentoLeituraServiceImpl.class);

    private final Clock clock;
    private final MeterRegistry metrics;
    private final int janelaSegundos;
    private final int limiteLeituras;
    private final int limiteEnumeracao;
    private final String responsavel;
    private final ConcurrentHashMap<Chave, Janela> janelas = new ConcurrentHashMap<>();

    public MonitoramentoLeituraServiceImpl(Clock clock, MeterRegistry metrics,
            @Value("${app.monitoramento-leitura.janela-segundos:60}") int janelaSegundos,
            @Value("${app.monitoramento-leitura.limite-leituras:60}") int limiteLeituras,
            @Value("${app.monitoramento-leitura.limite-recursos-distintos:20}") int limiteEnumeracao,
            @Value("${app.monitoramento-leitura.responsavel:DevSecOps}") String responsavel) {
        this.clock = clock;
        this.metrics = metrics;
        this.janelaSegundos = janelaSegundos;
        this.limiteLeituras = limiteLeituras;
        this.limiteEnumeracao = limiteEnumeracao;
        this.responsavel = responsavel;
    }

    @Override
    public void registrar(String identidade, String origem, String rota, String recurso, int status,
            String correlationId) {
        long numeroJanela = clock.instant().getEpochSecond() / janelaSegundos;
        Chave chave = new Chave(identidade, origem, rota);
        Janela janela = janelas.compute(chave, (ignorada, atual) ->
                atual == null || atual.numero != numeroJanela ? new Janela(numeroJanela) : atual);
        int leituras = janela.leituras.incrementAndGet();
        if (recurso != null) {
            janela.recursos.add(recurso);
        }
        Counter.builder("security.sensitive.reads")
                .description("Leituras em endpoints sensíveis")
                .tag("route", rota).tag("result", Integer.toString(status / 100) + "xx")
                .register(metrics).increment();

        if (leituras > limiteLeituras && janela.alertas.add("volume")) {
            alertar("HIGH", "volume", identidade, origem, rota, status, correlationId, leituras,
                    janela.recursos.size());
        }
        if (janela.recursos.size() > limiteEnumeracao && janela.alertas.add("enumeracao")) {
            alertar("CRITICAL", "enumeracao", identidade, origem, rota, status, correlationId, leituras,
                    janela.recursos.size());
        }
        if (janelas.size() > 10_000) {
            janelas.entrySet().removeIf(entry -> entry.getValue().numero < numeroJanela - 1);
        }
    }

    private void alertar(String severidade, String motivo, String identidade, String origem, String rota,
            int status, String correlationId, int leituras, int distintos) {
        Counter.builder("security.read.anomalies")
                .tag("severity", severidade).tag("reason", motivo).tag("route", rota)
                .register(metrics).increment();
        LOG.warn("SECURITY_READ_ANOMALY severity={} responsible={} identity={} origin={} route={} result={} "
                        + "correlation_id={} reason={} reads={} distinct_resources={}",
                severidade, responsavel, identidade, origem, rota, status, correlationId, motivo, leituras, distintos);
    }

    private record Chave(String identidade, String origem, String rota) { }

    private static final class Janela {
        private final long numero;
        private final AtomicInteger leituras = new AtomicInteger();
        private final Set<String> recursos = ConcurrentHashMap.newKeySet();
        private final Set<String> alertas = ConcurrentHashMap.newKeySet();
        private Janela(long numero) { this.numero = numero; }
    }
}
