package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.AuthResponseDTO;
import br.ifpe.gestaorefeitorio.dto.LoginLocalRequestDTO;
import br.ifpe.gestaorefeitorio.exception.CredenciaisInvalidasException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
public class LoginLocalServiceImpl implements LoginLocalService {

    // O BCrypt só considera os primeiros 72 bytes e a biblioteca rejeita senhas maiores.
    private static final int TAMANHO_MAXIMO_SENHA_BYTES = 72;
    private static final String SENHA_FICTICIA = "senha-ficticia-para-equalizar-tempo";

    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final TentativasLoginService tentativasLoginService;
    private final AlertaSegurancaService alertaSegurancaService;
    private final AuditoriaService auditoriaService;
    // Comparado quando não há hash real, pra o tempo de resposta não revelar quais contas existem.
    private final String hashFicticio;

    public LoginLocalServiceImpl(UsuarioRepository usuarioRepository, JwtService jwtService,
                                 PasswordEncoder passwordEncoder, TentativasLoginService tentativasLoginService,
                                 AlertaSegurancaService alertaSegurancaService, AuditoriaService auditoriaService) {
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.tentativasLoginService = tentativasLoginService;
        this.alertaSegurancaService = alertaSegurancaService;
        this.auditoriaService = auditoriaService;
        this.hashFicticio = passwordEncoder.encode(SENHA_FICTICIA);
    }

    @Override
    @Transactional
    public AuthResponseDTO autenticar(LoginLocalRequestDTO request, String ip) {
        String email = EmailNormalizado.de(request.email());
        log.debug("Tentativa de login local: {} (IP {})", LogSeguro.email(email), ip);
        tentativasLoginService.verificarBloqueio(email, ip);

        // Conta do Google não entra por senha (#464), mesmo que um hash tenha sido gravado por fora da aplicação.
        Optional<Usuario> encontrado = usuarioRepository.findByEmail(email).filter(Usuario::isContaLocal);
        String hash = encontrado.map(Usuario::getSenhaHash).orElse(null);
        boolean senhaConfere = senhaConfere(request.senha(), hash);

        if (encontrado.isEmpty() || !senhaConfere || !encontrado.get().isAtivo()) {
            TentativasLoginService.ResultadoFalha resultado = tentativasLoginService.registrarFalha(email, ip);
            auditarFalha(encontrado, resultado);
            switch (resultado) {
                case BLOQUEOU_IP -> log.warn("Login local de {} bloqueado para o IP {} após tentativas erradas",
                        LogSeguro.email(email), ip);
                case BLOQUEOU_CONTA -> {
                    log.warn("Login local de {} bloqueado para todos os IPs: tentativas erradas de vários endereços "
                            + "(a última do IP {})", LogSeguro.email(email), ip);
                    alertaSegurancaService.avisarContaBloqueada(email);
                }
                case CONTADA -> log.info("Login local negado: {} (IP {})", LogSeguro.email(email), ip);
            }
            throw new CredenciaisInvalidasException();
        }

        Usuario usuario = encontrado.get();
        tentativasLoginService.registrarSucesso(email, ip);
        if (usuario.getPrimeiroAcessoEm() == null) {
            usuario.setPrimeiroAcessoEm(Instant.now());
            usuarioRepository.save(usuario);
            log.info("Primeiro acesso registrado: {}", LogSeguro.email(email));
        }

        String token = jwtService.gerarToken(usuario);
        auditoriaService.registrarLoginRealizado(usuario.getId());
        log.info("Login local realizado: {}", LogSeguro.email(email));
        return new AuthResponseDTO(token, usuario.getNome(), usuario.getEmail(), usuario.getPerfil());
    }

    // Só para conta que existe (#470): falhas com e-mails inventados ficam no log, sem encher a trilha.
    private void auditarFalha(Optional<Usuario> encontrado, TentativasLoginService.ResultadoFalha resultado) {
        encontrado.ifPresent(usuario -> auditoriaService.registrarLoginRecusado(
                resultado == TentativasLoginService.ResultadoFalha.CONTADA
                        ? AcaoAuditoria.LOGIN_FALHA
                        : AcaoAuditoria.LOGIN_BLOQUEADO,
                usuario.getId()));
    }

    // Sempre roda um BCrypt (contra o hash real ou o fictício) para o tempo ser o mesmo em todos os casos.
    private boolean senhaConfere(String senha, String hash) {
        boolean senhaValida = senha.getBytes(StandardCharsets.UTF_8).length <= TAMANHO_MAXIMO_SENHA_BYTES;
        boolean confere = passwordEncoder.matches(senhaValida ? senha : SENHA_FICTICIA,
                hash != null ? hash : hashFicticio);
        return senhaValida && hash != null && confere;
    }
}
