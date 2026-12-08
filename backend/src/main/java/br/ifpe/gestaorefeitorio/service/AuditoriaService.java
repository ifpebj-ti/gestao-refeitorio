package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.FiltroAuditoriaDTO;
import br.ifpe.gestaorefeitorio.dto.PaginaDTO;
import br.ifpe.gestaorefeitorio.dto.RegistroAuditoriaDTO;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface AuditoriaService {

    /**
     * Registra uma ação sobre a conta {@code alvoId}, feita pelo usuário autenticado na requisição.
     * Grava na mesma transação da operação: se ela for desfeita, o registro também é.
     */
    void registrar(AcaoAuditoria acao, UUID alvoId, String detalhe);

    /** Registra o login da conta {@code usuarioId}, que é o ator, na transação do próprio login. */
    void registrarLoginRealizado(UUID usuarioId);

    /**
     * Registra a falha ou o bloqueio de login da conta {@code usuarioId} numa transação própria: o login lança
     * exceção e desfaz a dele, e o registro precisa ficar. Sem ator, porque ninguém está autenticado.
     */
    void registrarLoginRecusado(AcaoAuditoria acao, UUID usuarioId);

    PaginaDTO<RegistroAuditoriaDTO> consultar(FiltroAuditoriaDTO filtro, Pageable paginacao);
}
