package br.ifpe.gestaorefeitorio.service;

import java.time.Duration;
import java.util.Optional;

public interface LimiteRequisicoesService {

    /**
     * Conta uma requisição do usuário na janela de 1 minuto atual (#487).
     *
     * @return vazio se ainda está dentro do limite; senão, quanto falta para a janela virar (o {@code Retry-After}).
     */
    Optional<Duration> registrar(String chave);
}
