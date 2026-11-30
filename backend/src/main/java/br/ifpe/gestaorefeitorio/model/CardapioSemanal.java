package br.ifpe.gestaorefeitorio.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Grade da semana vigente (#508): uma linha só, com o conteúdo em JSONB já validado pelo DTO. */
@Entity
@Table(name = "cardapio_semanal")
@Getter
@Setter
@NoArgsConstructor
public class CardapioSemanal {

    public static final short ID_SEMANA_VIGENTE = 1;

    @Id
    private Short id = ID_SEMANA_VIGENTE;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String conteudo;

    @Column(nullable = false)
    private Instant atualizadoEm = Instant.now();

    @ManyToOne(optional = false)
    @JoinColumn(name = "atualizado_por")
    private Usuario atualizadoPor;
}
