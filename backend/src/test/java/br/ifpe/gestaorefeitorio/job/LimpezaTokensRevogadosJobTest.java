package br.ifpe.gestaorefeitorio.job;

import br.ifpe.gestaorefeitorio.service.SessaoService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LimpezaTokensRevogadosJobTest {

    private final SessaoService sessaoService = mock(SessaoService.class);
    private final LimpezaTokensRevogadosJob job = new LimpezaTokensRevogadosJob(sessaoService);

    @Test
    void deveApagarOsTokensRevogadosJaExpirados() {
        when(sessaoService.limparRevogadosExpirados()).thenReturn(2).thenReturn(0);

        job.limpar();
        job.limpar();

        verify(sessaoService, org.mockito.Mockito.times(2)).limparRevogadosExpirados();
    }
}
