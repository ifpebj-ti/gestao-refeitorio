package br.ifpe.gestaorefeitorio.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;

import br.ifpe.gestaorefeitorio.dto.AuthResponseDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioAutenticadoDTO;
import br.ifpe.gestaorefeitorio.exception.UsuarioInativoException;
import br.ifpe.gestaorefeitorio.exception.UsuarioNaoEncontradoException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import br.ifpe.gestaorefeitorio.security.GoogleTokenValidator;
import br.ifpe.gestaorefeitorio.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final GoogleTokenValidator googleTokenValidator;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final AuditoriaService auditoriaService;

    @Override
    public AuthResponseDTO autenticarComGoogle(String idToken) {
        GoogleIdToken.Payload payload = googleTokenValidator.validar(idToken);
        String email = EmailNormalizado.de(payload.getEmail());

        log.debug("Validando login para e-mail extraído do id_token do Google: {}", LogSeguro.email(email));

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.info("Login negado: e-mail {} não está cadastrado", LogSeguro.email(email));
                    return new UsuarioNaoEncontradoException();
                });

        // Conta LOCAL entra só por senha (#464). Mesma resposta de e-mail não cadastrado, para não revelar a conta.
        if (usuario.isContaLocal()) {
            auditoriaService.registrarLoginRecusado(AcaoAuditoria.LOGIN_FALHA, usuario.getId());
            log.info("Login negado: {} é uma conta local e não entra pelo Google", LogSeguro.email(email));
            throw new UsuarioNaoEncontradoException();
        }

        if (!usuario.isAtivo()) {
            auditoriaService.registrarLoginRecusado(AcaoAuditoria.LOGIN_FALHA, usuario.getId());
            log.info("Login negado: usuário {} está inativo", LogSeguro.email(email));
            throw new UsuarioInativoException();
        }

        if (usuario.getPrimeiroAcessoEm() == null) {
            usuario.setPrimeiroAcessoEm(Instant.now());
            usuarioRepository.save(usuario);
            log.info("Primeiro acesso registrado: {}", LogSeguro.email(email));
        }

        String token = jwtService.gerarToken(usuario);
        auditoriaService.registrarLoginRealizado(usuario.getId());
        log.info("Login realizado com sucesso: {}", LogSeguro.email(email));

        return new AuthResponseDTO(token, usuario.getNome(), usuario.getEmail(), usuario.getPerfil());
    }

    @Override
    public UsuarioAutenticadoDTO usuarioAutenticado(Usuario usuario) {
        return new UsuarioAutenticadoDTO(usuario.getNome(), usuario.getEmail(), usuario.getPerfil());
    }
}
