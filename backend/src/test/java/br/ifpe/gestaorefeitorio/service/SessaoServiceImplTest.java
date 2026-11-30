package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.model.TokenRevogado;
import br.ifpe.gestaorefeitorio.repository.TokenRevogadoRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SessaoServiceImplTest {

    private static final Instant AGORA = Instant.parse("2026-11-30T03:00:00Z");

    private final JwtService jwtService = mock(JwtService.class);
    private final TokenRevogadoRepository repository = mock(TokenRevogadoRepository.class);
    private final SessaoServiceImpl sessaoService =
            new SessaoServiceImpl(jwtService, repository, Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void deveRevogarOIdDoTokenGuardandoQuandoEleExpiraria() {
        UUID jti = UUID.randomUUID();
        Instant expiraEm = AGORA.plusSeconds(3600);
        when(jwtService.ler("token")).thenReturn(Optional.of(new JwtService.TokenJwt("a@ifpe.edu.br", jti, 0, expiraEm)));

        sessaoService.encerrar("token");

        ArgumentCaptor<TokenRevogado> salvo = ArgumentCaptor.forClass(TokenRevogado.class);
        verify(repository).save(salvo.capture());
        assertThat(salvo.getValue().getJti()).isEqualTo(jti);
        assertThat(salvo.getValue().getExpiraEm()).isEqualTo(expiraEm);
    }

    @Test
    void naoDeveRevogarDuasVezesOMesmoToken() {
        UUID jti = UUID.randomUUID();
        when(jwtService.ler("token")).thenReturn(Optional.of(new JwtService.TokenJwt("a@ifpe.edu.br", jti, 0, AGORA)));
        when(repository.existsById(jti)).thenReturn(true);

        sessaoService.encerrar("token");

        verify(repository, never()).save(any());
    }

    @Test
    void semTokenComTokenInvalidoOuAntigoNaoHaOQueRevogar() {
        when(jwtService.ler("invalido")).thenReturn(Optional.empty());
        when(jwtService.ler("antigo")).thenReturn(Optional.of(new JwtService.TokenJwt("a@ifpe.edu.br", null, 0, AGORA)));

        sessaoService.encerrar(null);
        sessaoService.encerrar("invalido");
        sessaoService.encerrar("antigo");

        verifyNoInteractions(repository);
    }

    @Test
    void limpezaDeveApagarOsQueExpiraramAteAgora() {
        when(repository.apagarExpirados(AGORA)).thenReturn(4);

        assertThat(sessaoService.limparRevogadosExpirados()).isEqualTo(4);
    }
}
