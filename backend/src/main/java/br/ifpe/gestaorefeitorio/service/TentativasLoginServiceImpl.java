package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.LoginBloqueadoException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Em memória porque a aplicação roda numa instância só; reiniciar o backend zera os bloqueios.
@Service
public class TentativasLoginServiceImpl implements TentativasLoginService {

    /** Falhas seguidas de um mesmo IP para um e-mail até bloquear aquele IP (#365). */
    static final int MAXIMO_FALHAS_POR_IP = 5;
    /**
     * Falhas para um e-mail somando todos os IPs até bloquear a conta inteira (#507). Bem acima do limite por IP:
     * travar a conta de propósito passa a exigir vários IPs, e isso já é um ataque que deve mesmo ser barrado.
     */
    static final int MAXIMO_FALHAS_POR_CONTA = 20;
    static final Duration DURACAO_BLOQUEIO = Duration.ofMinutes(15);
    // Falhas mais antigas que isso deixam de contar: "seguidas" é dentro dessa janela.
    static final Duration JANELA_FALHAS = Duration.ofMinutes(15);
    // Acima disso, os registros vencidos são descartados, para e-mails e IPs aleatórios não crescerem a memória.
    static final int LIMITE_REGISTROS = 10_000;

    private final Clock clock;
    private final Map<String, Registro> porIp = new ConcurrentHashMap<>();
    private final Map<String, Registro> porConta = new ConcurrentHashMap<>();

    public TentativasLoginServiceImpl(Clock clock) {
        this.clock = clock;
    }

    private static String chave(String email, String ip) {
        return email + "|" + ip;
    }

    @Override
    public void verificarBloqueio(String email, String ip) {
        Instant agora = clock.instant();
        verificar(porConta, email, agora);
        verificar(porIp, chave(email, ip), agora);
    }

    private static void verificar(Map<String, Registro> registros, String chave, Instant agora) {
        Registro registro = registros.get(chave);
        if (registro == null || registro.bloqueadoAte() == null) {
            return;
        }
        if (agora.isBefore(registro.bloqueadoAte())) {
            long segundos = Math.max(1, Duration.between(agora, registro.bloqueadoAte()).toSeconds());
            throw new LoginBloqueadoException(segundos);
        }
        registros.remove(chave, registro);
    }

    @Override
    public ResultadoFalha registrarFalha(String email, String ip) {
        Instant agora = clock.instant();
        boolean contaBloqueada = contar(porConta, email, MAXIMO_FALHAS_POR_CONTA, agora);
        boolean ipBloqueado = contar(porIp, chave(email, ip), MAXIMO_FALHAS_POR_IP, agora);
        if (contaBloqueada) {
            return ResultadoFalha.BLOQUEOU_CONTA;
        }
        return ipBloqueado ? ResultadoFalha.BLOQUEOU_IP : ResultadoFalha.CONTADA;
    }

    /** @return true quando esta falha é a que acabou de bloquear a chave. */
    private static boolean contar(Map<String, Registro> registros, String chave, int maximo, Instant agora) {
        if (registros.size() > LIMITE_REGISTROS) {
            registros.values().removeIf(registro -> registro.vencido(agora));
        }
        Registro atualizado = registros.compute(chave, (k, atual) -> {
            int falhas = atual == null || atual.vencido(agora) ? 1 : atual.falhas() + 1;
            Instant bloqueadoAte = falhas >= maximo ? agora.plus(DURACAO_BLOQUEIO) : null;
            return new Registro(falhas, agora, bloqueadoAte);
        });
        return atualizado.falhas() == maximo;
    }

    @Override
    public void registrarSucesso(String email, String ip) {
        porIp.remove(chave(email, ip));
    }

    @Override
    public void limpar(String email) {
        porConta.remove(email);
        porIp.keySet().removeIf(chave -> chave.startsWith(email + "|"));
    }

    private record Registro(int falhas, Instant ultimaFalha, Instant bloqueadoAte) {

        boolean vencido(Instant agora) {
            if (bloqueadoAte != null) {
                return !agora.isBefore(bloqueadoAte);
            }
            return !agora.isBefore(ultimaFalha.plus(JANELA_FALHAS));
        }
    }
}
