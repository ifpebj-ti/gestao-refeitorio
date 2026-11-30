package br.ifpe.gestaorefeitorio.repository;

import br.ifpe.gestaorefeitorio.dto.NotaResumoDTO;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.Nota;
import br.ifpe.gestaorefeitorio.model.NotaDocumento;
import br.ifpe.gestaorefeitorio.model.Remetente;
import br.ifpe.gestaorefeitorio.model.enums.StatusNota;
import br.ifpe.gestaorefeitorio.model.enums.TipoNota;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Criteria em vez de {@code @Query} com {@code (:param IS NULL OR ...)}: com parâmetro nulo o Postgres não
 * infere o tipo (mesmo motivo de {@link MovimentacaoSpecifications}). Só os filtros informados entram, todos
 * como parâmetros. A projeção monta o DTO direto, sem carregar a nota, as entradas nem o arquivo do documento.
 */
public class NotaRepositoryCustomImpl implements NotaRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<NotaResumoDTO> listarResumos(StatusNota status, TipoNota tipo, UUID remetenteId,
                                             LocalDate dataInicio, LocalDate dataFim) {
        Filtros filtros = new Filtros(status, tipo, remetenteId, dataInicio, dataFim);
        return entityManager.createQuery(consultaDeResumos(filtros, Sort.unsorted())).getResultList();
    }

    @Override
    public Page<NotaResumoDTO> listarResumos(StatusNota status, TipoNota tipo, UUID remetenteId,
                                             LocalDate dataInicio, LocalDate dataFim, Pageable paginacao) {
        Filtros filtros = new Filtros(status, tipo, remetenteId, dataInicio, dataFim);
        List<NotaResumoDTO> pagina = entityManager.createQuery(consultaDeResumos(filtros, paginacao.getSort()))
                .setFirstResult((int) paginacao.getOffset())
                .setMaxResults(paginacao.getPageSize())
                .getResultList();
        return new PageImpl<>(pagina, paginacao, contar(filtros));
    }

    private record Filtros(StatusNota status, TipoNota tipo, UUID remetenteId,
                           LocalDate dataInicio, LocalDate dataFim) {
    }

    private CriteriaQuery<NotaResumoDTO> consultaDeResumos(Filtros filtros, Sort ordem) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<NotaResumoDTO> query = cb.createQuery(NotaResumoDTO.class);
        Root<Nota> nota = query.from(Nota.class);
        Join<Nota, Remetente> remetente = nota.join("remetente");

        Subquery<Long> quantidadeEntradas = query.subquery(Long.class);
        Root<Nota> notaDaContagem = quantidadeEntradas.correlate(nota);
        Join<Nota, Movimentacao> entrada = notaDaContagem.join("movimentacoes");
        quantidadeEntradas.select(cb.count(entrada));

        Subquery<Integer> documento = query.subquery(Integer.class);
        Root<NotaDocumento> notaDocumento = documento.from(NotaDocumento.class);
        documento.select(cb.literal(1)).where(cb.equal(notaDocumento.get("nota"), nota));

        query.select(cb.construct(NotaResumoDTO.class,
                nota.get("id"),
                nota.get("numero"),
                nota.get("tipo"),
                nota.get("data"),
                remetente.get("nome"),
                nota.get("responsavelEntrega"),
                nota.get("status"),
                quantidadeEntradas,
                cb.<Boolean>selectCase().when(cb.exists(documento), true).otherwise(false)));
        query.where(predicados(cb, nota, remetente, filtros));
        query.orderBy(ordenacao(cb, nota, ordem));
        return query;
    }

    private long contar(Filtros filtros) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<Nota> nota = query.from(Nota.class);
        Join<Nota, Remetente> remetente = nota.join("remetente");
        query.select(cb.count(nota)).where(predicados(cb, nota, remetente, filtros));
        return entityManager.createQuery(query).getSingleResult();
    }

    private static Predicate[] predicados(CriteriaBuilder cb, Root<Nota> nota, Join<Nota, Remetente> remetente,
                                          Filtros filtros) {
        List<Predicate> predicados = new ArrayList<>();
        if (filtros.status() != null) {
            predicados.add(cb.equal(nota.get("status"), filtros.status()));
        }
        if (filtros.tipo() != null) {
            predicados.add(cb.equal(nota.get("tipo"), filtros.tipo()));
        }
        if (filtros.remetenteId() != null) {
            predicados.add(cb.equal(remetente.get("id"), filtros.remetenteId()));
        }
        if (filtros.dataInicio() != null) {
            predicados.add(cb.greaterThanOrEqualTo(nota.get("data"), filtros.dataInicio()));
        }
        if (filtros.dataFim() != null) {
            predicados.add(cb.lessThanOrEqualTo(nota.get("data"), filtros.dataFim()));
        }
        return predicados.toArray(Predicate[]::new);
    }

    // Sem ordenação pedida, data da nota mais antiga primeiro. criadoEm sempre desempata, para a ordem (e as
    // páginas) serem estáveis entre uma requisição e outra.
    private static List<Order> ordenacao(CriteriaBuilder cb, Root<Nota> nota, Sort ordem) {
        List<Order> ordens = new ArrayList<>();
        if (ordem.isUnsorted()) {
            ordens.add(cb.asc(nota.get("data")));
        }
        for (Sort.Order criterio : ordem) {
            ordens.add(criterio.isAscending()
                    ? cb.asc(nota.get(criterio.getProperty()))
                    : cb.desc(nota.get(criterio.getProperty())));
        }
        ordens.add(cb.asc(nota.get("criadoEm")));
        return ordens;
    }
}
