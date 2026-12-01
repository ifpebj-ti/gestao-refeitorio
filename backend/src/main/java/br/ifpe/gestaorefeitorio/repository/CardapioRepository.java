package br.ifpe.gestaorefeitorio.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.ifpe.gestaorefeitorio.model.Cardapio;

import java.time.LocalDate;
import java.util.UUID;

public interface CardapioRepository extends JpaRepository<Cardapio, UUID> {

    // Mesma comparação do índice uk_cardapios_data_refeicao (V31): refeição sem espaços nas pontas e em minúsculas.
    @Query("""
            select count(c) > 0 from Cardapio c
            where c.data = :data and lower(trim(c.refeicao)) = lower(trim(:refeicao))
            """)
    boolean existeNaDataERefeicao(@Param("data") LocalDate data, @Param("refeicao") String refeicao);

    // Na edição, o próprio cardápio não conta como duplicado.
    @Query("""
            select count(c) > 0 from Cardapio c
            where c.data = :data and lower(trim(c.refeicao)) = lower(trim(:refeicao)) and c.id <> :id
            """)
    boolean existeOutroNaDataERefeicao(@Param("data") LocalDate data, @Param("refeicao") String refeicao,
                                       @Param("id") UUID id);
}
