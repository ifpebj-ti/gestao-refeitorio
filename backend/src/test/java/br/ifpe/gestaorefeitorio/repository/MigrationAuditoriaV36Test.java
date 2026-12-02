package br.ifpe.gestaorefeitorio.repository;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V36 (#470): a trilha de auditoria só aceita inclusão, até para quem tem UPDATE e DELETE na tabela, e as contas
 * que já existiam continuam sem marca de anonimização.
 */
@Testcontainers
class MigrationAuditoriaV36Test {

    private static final String USUARIO = "e3600000-0000-0000-0000-000000000001";

    @Container
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private Flyway flyway(String alvo) {
        var config = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        return (alvo == null ? config : config.target(alvo)).load();
    }

    private Connection conexao() throws SQLException {
        return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    private int executar(String comando) throws SQLException {
        try (Connection conexao = conexao(); Statement sql = conexao.createStatement()) {
            return sql.executeUpdate(comando);
        }
    }

    private String consultar(String consulta) throws SQLException {
        try (Connection conexao = conexao();
             Statement sql = conexao.createStatement();
             ResultSet resultado = sql.executeQuery(consulta)) {
            return resultado.next() ? resultado.getString(1) : null;
        }
    }

    @BeforeEach
    void bancoComUmaContaAntesDaV36() throws SQLException {
        flyway(null).clean();
        flyway("35").migrate();
        executar("""
                INSERT INTO usuarios (id, nome, email, perfil, ativo)
                VALUES ('%s', 'Nutri', 'nutri-v36@ifpe.edu.br', 'NUTRICIONISTA', true)
                """.formatted(USUARIO));
        flyway(null).migrate();
    }

    @Test
    void contasExistentesNaoDevemFicarAnonimizadas() throws SQLException {
        assertThat(consultar("SELECT anonimizado_em FROM usuarios WHERE id = '" + USUARIO + "'")).isNull();
        assertThat(consultar("SELECT nome FROM usuarios WHERE id = '" + USUARIO + "'")).isEqualTo("Nutri");
    }

    @Test
    void trilhaDeveAceitarInclusaoERecusarAlteracaoEExclusao() throws SQLException {
        assertThat(executar("""
                INSERT INTO auditoria (acao, ator_id, alvo_tipo, alvo_id, detalhe)
                VALUES ('USUARIO_DESATIVADO', '%s', 'USUARIO', '%s', NULL)
                """.formatted(USUARIO, USUARIO))).isEqualTo(1);
        assertThat(consultar("SELECT ocorrido_em IS NOT NULL FROM auditoria")).isEqualTo("t");

        assertThatThrownBy(() -> executar("UPDATE auditoria SET acao = 'USUARIO_REATIVADO'"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("não aceita alteração nem exclusão");
        assertThatThrownBy(() -> executar("DELETE FROM auditoria"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("não aceita alteração nem exclusão");

        assertThat(consultar("SELECT acao FROM auditoria")).isEqualTo("USUARIO_DESATIVADO");
    }
}
