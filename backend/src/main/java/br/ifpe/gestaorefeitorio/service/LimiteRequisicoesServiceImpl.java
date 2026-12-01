package br.ifpe.gestaorefeitorio.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Janela fixa de 1 minuto por usuário, em memória, como o bloqueio de tentativas de login: com uma instância
 * só do backend, não precisa de Redis. Reiniciar a aplicação zera os contadores, o que só alivia o limite.
 */
@Slf4j
@Service
public class LimiteRequisicoesServiceImpl implements LimiteRequisicoesService {

    static final Duration JANELA = Duration.ofMinutes(1);
    // Acima disso, as janelas já encerradas são descartadas, para o mapa não crescer sem fim.
    private static final int LIMPEZA_ACIMA_DE = 10_000;

    private final Map<String, Janela> janelas = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int limitePorMinuto;

    public LimiteRequisicoesServiceImpl(Clock clock,
                                        @Value("${app.limite-requisicoes.por-minuto:300}") int limitePorMinuto) {
        this.clock = clock;
        this.limitePorMinuto = limitePorMinuto;
    }

    private record Janela(Instant inicio, int requisicoes) {
        boolean encerradaEm(Instant agora) {
            return !agora.isBefore(inicio.plus(JANELA));
        }
    }

    @Override
    public Optional<Duration> registrar(String chave) {
        Instant agora = clock.instant();
        Janela janela = janelas.compute(chave, (k, atual) -> atual == null || atual.encerradaEm(agora)
                ? new Janela(agora, 1)
                : new Janela(atual.inicio(), atual.requisicoes() + 1));

        if (janelas.size() > LIMPEZA_ACIMA_DE) {
            janelas.values().removeIf(j -> j.encerradaEm(agora));
        }
        if (janela.requisicoes() <= limitePorMinuto) {
            return Optional.empty();
        }
        // Só a primeira recusa da janela vai para o log, para um laço de requisições não inundar o log.
        if (janela.requisicoes() == limitePorMinuto + 1) {
            log.info("Limite de {} requisições por minuto atingido por {}", limitePorMinuto, chave);
        }
        return Optional.of(Duration.between(agora, janela.inicio().plus(JANELA)));
    }
}
