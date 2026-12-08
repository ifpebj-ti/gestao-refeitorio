package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
public class AlertaSegurancaServiceImpl implements AlertaSegurancaService {

    static final Duration INTERVALO_ENTRE_AVISOS = Duration.ofHours(1);
    private static final String ASSUNTO = "[Gestão Refeitório] Login bloqueado por muitas tentativas";

    private final UsuarioRepository usuarioRepository;
    private final EmailService emailService;
    private final Clock clock;
    // Em memória, como o bloqueio: um ataque longo gera um aviso por hora, e não um a cada bloqueio.
    private final Map<String, Instant> ultimoAviso = new ConcurrentHashMap<>();

    public AlertaSegurancaServiceImpl(UsuarioRepository usuarioRepository, EmailService emailService, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.emailService = emailService;
        this.clock = clock;
    }

    @Override
    public void avisarContaBloqueada(String email) {
        Instant agora = clock.instant();
        Instant anterior = ultimoAviso.get(email);
        if (anterior != null && agora.isBefore(anterior.plus(INTERVALO_ENTRE_AVISOS))) {
            return;
        }
        ultimoAviso.put(email, agora);

        String corpo = """
                O login com e-mail e senha da conta %s foi bloqueado por 15 minutos: ela recebeu muitas \
                tentativas com senha errada, vindas de vários endereços.

                Se não foi o próprio usuário, pode ser uma tentativa de descobrir a senha. Vale conferir com ele \
                e, se for o caso, redefinir a senha pela gestão de usuários.
                """.formatted(email);
        for (Usuario admin : usuarioRepository.findByPerfilAndAtivoTrue(Perfil.ADMIN)) {
            try {
                emailService.enviar(admin.getEmail(), ASSUNTO, corpo);
            } catch (EnvioEmailException e) {
                log.error("Aviso de conta bloqueada não enviado para o ADMIN {}", LogSeguro.email(admin.getEmail()));
            }
        }
    }
}
