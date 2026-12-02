package br.ifpe.gestaorefeitorio.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.ProvedorAutenticacao;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Perfil perfil;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(nullable = false, updatable = false)
    private Instant criadoEm = Instant.now();

    private Instant primeiroAcessoEm;

    /** Hash BCrypt da senha local; nulo quando o usuário só entra pelo Google. */
    @Column(name = "senha_hash", length = 100)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "provedor_autenticacao", nullable = false, length = 10)
    private ProvedorAutenticacao provedorAutenticacao = ProvedorAutenticacao.GOOGLE;

    /** Vai dentro do JWT; quando sobe, todos os tokens já emitidos para o usuário param de valer (#460). */
    @Column(name = "versao_sessao", nullable = false)
    private int versaoSessao = 0;

    /** Preenchido quando o ADMIN anonimiza a conta (#470): nome e e-mail já não são os originais. */
    @Column(name = "anonimizado_em")
    private Instant anonimizadoEm;

    public boolean isAnonimizado() {
        return anonimizadoEm != null;
    }

    public void encerrarTodasAsSessoes() {
        versaoSessao++;
    }

    public boolean isContaLocal() {
        return provedorAutenticacao == ProvedorAutenticacao.LOCAL;
    }
}
