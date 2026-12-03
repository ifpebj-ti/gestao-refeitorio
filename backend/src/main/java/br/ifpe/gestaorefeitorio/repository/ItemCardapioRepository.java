package br.ifpe.gestaorefeitorio.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.ifpe.gestaorefeitorio.dto.ProjecaoConsumoDTO;
import br.ifpe.gestaorefeitorio.model.ItemCardapio;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface ItemCardapioRepository extends JpaRepository<ItemCardapio, UUID> {
    List<ItemCardapio> findByCardapioId(UUID cardapioId);

    boolean existsByProdutoId(UUID produtoId);

    // Versão em lote de existsByProdutoId, para a listagem de produtos (#573).
    @Query("select distinct i.produto.id from ItemCardapio i where i.produto.id in :produtoIds")
    Set<UUID> buscarProdutosEmCardapio(@Param("produtoIds") Collection<UUID> produtoIds);

    // DELETE direto no banco, e não pelo contexto do Hibernate: na edição, os itens novos são inseridos
    // logo depois, e o Hibernate executaria os INSERTs antes dos DELETEs, violando uk_itens_cardapio_produto.
    @Modifying(flushAutomatically = true)
    @Query("delete from ItemCardapio i where i.cardapio.id = :cardapioId")
    void removerDoCardapio(@Param("cardapioId") UUID cardapioId);

    // Consolida todos os cardápios do período, somando por produto a quantidade estimada
    // (quantidadePorPessoa * pessoasEstimadas de cada cardápio) — US18/#157.
    @Query("""
            select new br.ifpe.gestaorefeitorio.dto.ProjecaoConsumoDTO(i.produto.id, i.produto.nome,
                    sum(i.quantidadePorPessoa * i.cardapio.pessoasEstimadas))
            from ItemCardapio i
            where i.cardapio.data between :dataInicio and :dataFim
            group by i.produto.id, i.produto.nome
            """)
    List<ProjecaoConsumoDTO> projetarConsumoPorPeriodo(
            @Param("dataInicio") LocalDate dataInicio, @Param("dataFim") LocalDate dataFim);
}
