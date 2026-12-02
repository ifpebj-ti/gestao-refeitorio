package br.ifpe.gestaorefeitorio.model;

import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** Registro da trilha de auditoria (#470). Imutável: o banco recusa UPDATE e DELETE nesta tabela. */
@Entity
@Table(name = "auditoria")
@Getter
@NoArgsConstructor
public class RegistroAuditoria {

    /** Tipo do registro afetado; hoje a trilha cobre as contas de usuário. */
    public static final String ALVO_USUARIO = "USUARIO";

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "ocorrido_em", nullable = false, updatable = false)
    private Instant ocorridoEm = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 50)
    private AcaoAuditoria acao;

    @Column(name = "ator_id", updatable = false)
    private UUID atorId;

    @Column(name = "alvo_tipo", nullable = false, updatable = false, length = 30)
    private String alvoTipo;

    @Column(name = "alvo_id", updatable = false)
    private UUID alvoId;

    @Column(updatable = false)
    private String detalhe;

    public RegistroAuditoria(AcaoAuditoria acao, UUID atorId, String alvoTipo, UUID alvoId, String detalhe) {
        this.acao = acao;
        this.atorId = atorId;
        this.alvoTipo = alvoTipo;
        this.alvoId = alvoId;
        this.detalhe = detalhe;
    }
}
