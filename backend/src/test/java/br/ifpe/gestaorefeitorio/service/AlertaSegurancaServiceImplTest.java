package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlertaSegurancaServiceImplTest {

    private final AtomicReference<Instant> agora = new AtomicReference<>(Instant.parse("2026-11-30T10:00:00Z"));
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

    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final EmailService emailService = mock(EmailService.class);
    private final AlertaSegurancaServiceImpl alerta = new AlertaSegurancaServiceImpl(usuarioRepository, emailService, relogio);

    private static Usuario admin(String email) {
        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setPerfil(Perfil.ADMIN);
        return usuario;
    }

    @Test
    void deveAvisarTodosOsAdminsAtivosNoMaximoUmaVezPorHoraPorConta() {
        when(usuarioRepository.findByPerfilAndAtivoTrue(Perfil.ADMIN))
                .thenReturn(List.of(admin("ti1@ifpe.edu.br"), admin("ti2@ifpe.edu.br")));

        alerta.avisarContaBloqueada("alvo@ifpe.edu.br");
        alerta.avisarContaBloqueada("alvo@ifpe.edu.br");

        verify(emailService).enviar(eq("ti1@ifpe.edu.br"), anyString(), contains("alvo@ifpe.edu.br"));
        verify(emailService).enviar(eq("ti2@ifpe.edu.br"), anyString(), contains("alvo@ifpe.edu.br"));

        agora.set(agora.get().plus(Duration.ofHours(1)));
        alerta.avisarContaBloqueada("alvo@ifpe.edu.br");

        verify(emailService, times(2)).enviar(eq("ti1@ifpe.edu.br"), anyString(), anyString());
    }

    @Test
    void falhaDeEmailNaoDeveSubirNemImpedirOsOutrosAvisos() {
        when(usuarioRepository.findByPerfilAndAtivoTrue(Perfil.ADMIN))
                .thenReturn(List.of(admin("ti1@ifpe.edu.br"), admin("ti2@ifpe.edu.br")));
        doThrow(new EnvioEmailException(new RuntimeException("smtp fora")))
                .when(emailService).enviar(eq("ti1@ifpe.edu.br"), anyString(), anyString());

        assertThatCode(() -> alerta.avisarContaBloqueada("alvo@ifpe.edu.br")).doesNotThrowAnyException();

        verify(emailService).enviar(eq("ti2@ifpe.edu.br"), anyString(), anyString());
    }
}
