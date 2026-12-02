package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.model.TokenRevogado;
import br.ifpe.gestaorefeitorio.repository.TokenRevogadoRepository;
import br.ifpe.gestaorefeitorio.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessaoServiceImpl implements SessaoService {

    private final JwtService jwtService;
    private final TokenRevogadoRepository tokenRevogadoRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void encerrar(String token) {
        if (token == null) {
            return;
        }
        jwtService.ler(token)
                .filter(lido -> lido.jti() != null)
                .ifPresent(lido -> {
                    if (!tokenRevogadoRepository.existsById(lido.jti())) {
                        tokenRevogadoRepository.save(new TokenRevogado(lido.jti(), lido.expiraEm()));
                    }
                    // Só o e-mail: o token, mesmo revogado, nunca vai para o log.
                    log.info("Sessão encerrada por logout: {}", LogSeguro.email(lido.email()));
                });
    }

    @Override
    @Transactional
    public int limparRevogadosExpirados() {
        return tokenRevogadoRepository.apagarExpirados(clock.instant());
    }
}
