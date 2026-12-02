package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.FiltroAuditoriaDTO;
import br.ifpe.gestaorefeitorio.dto.PaginaDTO;
import br.ifpe.gestaorefeitorio.dto.RegistroAuditoriaDTO;
import br.ifpe.gestaorefeitorio.model.RegistroAuditoria;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import br.ifpe.gestaorefeitorio.repository.AuditoriaRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditoriaServiceImpl implements AuditoriaService {

    // Mesmo fuso das demais consultas por data: o dia do filtro é o dia no campus.
    private static final ZoneId FUSO = ZoneId.of("America/Recife");

    private final AuditoriaRepository auditoriaRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional
    public void registrar(AcaoAuditoria acao, UUID alvoId, String detalhe) {
        salvar(new RegistroAuditoria(acao, idDoUsuarioAutenticado(), RegistroAuditoria.ALVO_USUARIO, alvoId, detalhe));
    }

    @Override
    @Transactional
    public void registrarLoginRealizado(UUID usuarioId) {
        salvar(new RegistroAuditoria(AcaoAuditoria.LOGIN_SUCESSO, usuarioId, RegistroAuditoria.ALVO_USUARIO,
                usuarioId, null));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarLoginRecusado(AcaoAuditoria acao, UUID usuarioId) {
        salvar(new RegistroAuditoria(acao, null, RegistroAuditoria.ALVO_USUARIO, usuarioId, null));
    }

    private void salvar(RegistroAuditoria registro) {
        auditoriaRepository.save(registro);
        log.debug("Auditoria: {} sobre {} por {}", registro.getAcao(), registro.getAlvoId(), registro.getAtorId());
    }

    private static UUID idDoUsuarioAutenticado() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && autenticacao.getPrincipal() instanceof Usuario usuario ? usuario.getId() : null;
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaDTO<RegistroAuditoriaDTO> consultar(FiltroAuditoriaDTO filtro, Pageable paginacao) {
        Periodos.validarFiltro(filtro.dataInicio(), filtro.dataFim());
        log.debug("Consulta da auditoria: {}", filtro);

        Page<RegistroAuditoria> pagina = auditoriaRepository.findAll(especificacao(filtro), paginacao);
        Map<UUID, String> nomes = nomesDosEnvolvidos(pagina);
        return PaginaDTO.de(pagina.map(registro -> new RegistroAuditoriaDTO(
                registro.getId(),
                registro.getOcorridoEm(),
                registro.getAcao(),
                registro.getAtorId(),
                nomes.get(registro.getAtorId()),
                registro.getAlvoTipo(),
                registro.getAlvoId(),
                nomes.get(registro.getAlvoId()),
                registro.getDetalhe())));
    }

    // Uma consulta só para todos os nomes da página, em vez de uma por registro.
    private Map<UUID, String> nomesDosEnvolvidos(Page<RegistroAuditoria> pagina) {
        Set<UUID> ids = pagina.stream()
                .flatMap(registro -> Stream.of(registro.getAtorId(), registro.getAlvoId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return usuarioRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Usuario::getId, Usuario::getNome, (a, b) -> a));
    }

    private static Specification<RegistroAuditoria> especificacao(FiltroAuditoriaDTO filtro) {
        return Stream.<Specification<RegistroAuditoria>>of(
                        filtro.dataInicio() == null ? null : (raiz, consulta, cb) ->
                                cb.greaterThanOrEqualTo(raiz.get("ocorridoEm"), inicioDoDia(filtro.dataInicio())),
                        // Fim inclusivo: tudo antes do início do dia seguinte.
                        filtro.dataFim() == null ? null : (raiz, consulta, cb) ->
                                cb.lessThan(raiz.get("ocorridoEm"), inicioDoDia(filtro.dataFim().plusDays(1))),
                        filtro.acao() == null ? null : (raiz, consulta, cb) -> cb.equal(raiz.get("acao"), filtro.acao()),
                        filtro.atorId() == null ? null : (raiz, consulta, cb) ->
                                cb.equal(raiz.get("atorId"), filtro.atorId()),
                        filtro.alvoId() == null ? null : (raiz, consulta, cb) ->
                                cb.equal(raiz.get("alvoId"), filtro.alvoId()))
                .filter(Objects::nonNull)
                .reduce(Specification::and)
                .orElse(Specification.unrestricted());
    }

    private static Instant inicioDoDia(LocalDate data) {
        return data.atStartOfDay(FUSO).toInstant();
    }
}
