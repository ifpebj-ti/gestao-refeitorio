package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.LoginBloqueadoException;
import br.ifpe.gestaorefeitorio.service.TentativasLoginService.ResultadoFalha;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TentativasLoginServiceImplTest {

    private static final String EMAIL = "nutri@ifpe.edu.br";
    private static final String IP = "200.10.0.1";
    private static final String OUTRO_IP = "200.10.0.2";

    private RelogioAjustavel relogio;
    private TentativasLoginServiceImpl service;

    @BeforeEach
    void setUp() {
        relogio = new RelogioAjustavel(Instant.parse("2026-11-13T12:00:00Z"));
        service = new TentativasLoginServiceImpl(relogio);
    }

    private void falhar(String ip, int vezes) {
        for (int i = 0; i < vezes; i++) {
            service.registrarFalha(EMAIL, ip);
        }
    }

    private void semBloqueio(String email, String ip) {
        assertThatCode(() -> service.verificarBloqueio(email, ip)).doesNotThrowAnyException();
    }

    @Test
    void deveBloquearOIpNaQuintaFalhaSeguida() {
        falhar(IP, 4);
        semBloqueio(EMAIL, IP);

        assertThat(service.registrarFalha(EMAIL, IP)).isEqualTo(ResultadoFalha.BLOQUEOU_IP);

        LoginBloqueadoException ex = assertThrows(LoginBloqueadoException.class,
                () -> service.verificarBloqueio(EMAIL, IP));
        assertThat(ex.getSegundosRestantes()).isEqualTo(Duration.ofMinutes(15).toSeconds());
    }

    // O bloqueio direcionado (#507): quem erra de um IP não trava o dono da conta entrando de outro.
    @Test
    void bloqueioDeUmIpNaoDeveAfetarOutroIpDaMesmaConta() {
        falhar(IP, 5);

        semBloqueio(EMAIL, OUTRO_IP);
        assertThat(service.registrarFalha(EMAIL, OUTRO_IP)).isEqualTo(ResultadoFalha.CONTADA);
    }

    @Test
    void falhasEspalhadasEmVariosIpsDevemBloquearAContaParaTodos() {
        // 4 falhas de cada IP, nunca chegando ao limite por IP.
        for (int i = 1; i <= 4; i++) {
            falhar("10.0.0." + i, 4);
        }
        assertThat(service.registrarFalha(EMAIL, "10.0.0.5")).isEqualTo(ResultadoFalha.CONTADA);
        falhar("10.0.0.6", 2);
        assertThat(service.registrarFalha(EMAIL, "10.0.0.6")).isEqualTo(ResultadoFalha.BLOQUEOU_CONTA);

        assertThrows(LoginBloqueadoException.class, () -> service.verificarBloqueio(EMAIL, "200.0.0.99"));
        semBloqueio("outro@ifpe.edu.br", "200.0.0.99");
    }

    @Test
    void deveLiberarDepoisDeQuinzeMinutos() {
        falhar(IP, 5);

        relogio.avancar(Duration.ofMinutes(15));

        semBloqueio(EMAIL, IP);
        assertThat(service.registrarFalha(EMAIL, IP)).isEqualTo(ResultadoFalha.CONTADA);
    }

    @Test
    void loginComSucessoDeveZerarSoAsFalhasDaqueleIp() {
        falhar(IP, 4);

        service.registrarSucesso(EMAIL, IP);

        assertThat(service.registrarFalha(EMAIL, IP)).isEqualTo(ResultadoFalha.CONTADA);
        falhar(IP, 3);
        semBloqueio(EMAIL, IP);
    }

    @Test
    void deveDesconsiderarFalhasForaDaJanela() {
        falhar(IP, 4);

        relogio.avancar(Duration.ofMinutes(16));

        assertThat(service.registrarFalha(EMAIL, IP)).isEqualTo(ResultadoFalha.CONTADA);
        semBloqueio(EMAIL, IP);
    }

    @Test
    void deveContarFalhasSeparadamentePorEmail() {
        falhar(IP, 5);

        semBloqueio("outro@ifpe.edu.br", IP);
    }

    @Test
    void limparDeveLiberarOEmailEmTodosOsIpsENaContaInteira() {
        falhar(IP, 5);
        for (int i = 1; i <= 5; i++) {
            falhar("10.0.1." + i, 4);
        }

        service.limpar(EMAIL);

        semBloqueio(EMAIL, IP);
        semBloqueio(EMAIL, "10.0.1.1");
    }

    private static final class RelogioAjustavel extends Clock {

        private Instant agora;

        RelogioAjustavel(Instant agora) {
            this.agora = agora;
        }

        void avancar(Duration duracao) {
            agora = agora.plus(duracao);
        }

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
            return agora;
        }
    }

    // Acima de 10 mil registros, os vencidos são descartados, inclusive os bloqueios que já expiraram.
    @Test
    void deveDescartarRegistrosVencidosQuandoPassaDoLimite() {
        falhar(IP, 5);
        for (int i = 0; i < 10_000; i++) {
            service.registrarFalha("conta-" + i + "@ifpe.edu.br", IP);
        }
        assertThat(registros("porIp")).hasSize(10_001);

        relogio.avancar(Duration.ofMinutes(16));
        service.registrarFalha("nova@ifpe.edu.br", IP);

        assertThat(registros("porIp")).containsOnlyKeys("nova@ifpe.edu.br|" + IP);
        assertThat(registros("porConta")).containsOnlyKeys("nova@ifpe.edu.br");
    }

    @SuppressWarnings("unchecked")
    private Map<String, ?> registros(String campo) {
        return (Map<String, ?>) ReflectionTestUtils.getField(service, campo);
    }
}
