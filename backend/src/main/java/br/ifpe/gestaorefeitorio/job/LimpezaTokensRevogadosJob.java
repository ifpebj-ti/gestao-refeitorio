package br.ifpe.gestaorefeitorio.job;

import br.ifpe.gestaorefeitorio.service.SessaoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Mantém pequena a tabela de tokens revogados pelo logout (#460): os já expirados não precisam mais dela. */
@Component
@RequiredArgsConstructor
@Slf4j
public class LimpezaTokensRevogadosJob {

    private final SessaoService sessaoService;

    // Todo dia às 03:00 no horário de Brasília, fora do horário de uso da cozinha.
    @Scheduled(cron = "0 0 3 * * *", zone = "America/Recife")
    public void limpar() {
        int apagados = sessaoService.limparRevogadosExpirados();
        if (apagados > 0) {
            log.info("{} token(s) revogado(s) já expirado(s) apagado(s)", apagados);
        }
    }
}
