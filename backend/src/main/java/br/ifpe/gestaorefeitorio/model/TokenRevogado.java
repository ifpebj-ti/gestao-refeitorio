package br.ifpe.gestaorefeitorio.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Sessão encerrada pelo logout (#460): o token com este jti deixa de valer antes de expirar. */
@Entity
@Table(name = "tokens_revogados")
@Getter
@Setter
@NoArgsConstructor
public class TokenRevogado {

    @Id
    private UUID jti;

    @Column(nullable = false)
    private Instant expiraEm;

    @Column(nullable = false, updatable = false)
    private Instant revogadoEm = Instant.now();

    public TokenRevogado(UUID jti, Instant expiraEm) {
        this.jti = jti;
        this.expiraEm = expiraEm;
    }
}
