package br.ifpe.gestaorefeitorio.repository;

import br.ifpe.gestaorefeitorio.dto.NotaResumoDTO;
import br.ifpe.gestaorefeitorio.model.enums.StatusNota;
import br.ifpe.gestaorefeitorio.model.enums.TipoNota;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface NotaRepositoryCustom {

    /**
     * Resumo das notas com os filtros informados, combinados com E; filtro nulo não é aplicado.
     * Ordenado pela data da nota, da mais antiga para a mais recente (US30/#292).
     */
    List<NotaResumoDTO> listarResumos(StatusNota status, TipoNota tipo, UUID remetenteId,
                                      LocalDate dataInicio, LocalDate dataFim);

    /**
     * Mesmos filtros, paginado no banco (#487). A ordenação vem do {@code Pageable}, com propriedades de
     * {@code Nota} já conferidas pelo controller; sem ordenação, vale a da listagem completa.
     */
    Page<NotaResumoDTO> listarResumos(StatusNota status, TipoNota tipo, UUID remetenteId,
                                      LocalDate dataInicio, LocalDate dataFim, Pageable paginacao);
}
