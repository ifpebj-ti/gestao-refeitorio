package br.ifpe.gestaorefeitorio.repository;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A V33 guarda uma única grade, a da semana vigente (#508): uma segunda linha é recusada pelo banco. */
@Testcontainers
class MigrationCardapioSemanalV33Test {

    @Container
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @BeforeAll
    static void migrar() {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    private void executar(String comando) throws SQLException {
        try (Connection conexao = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword());
             Statement sql = conexao.createStatement()) {
            sql.executeUpdate(comando);
        }
    }

    @Test
    void deveAceitarSoALinhaDaSemanaVigente() throws SQLException {
        executar("INSERT INTO usuarios (id, nome, email, perfil, ativo) "
                + "VALUES ('e1000000-0000-0000-0000-000000000001', 'Nutri', 'nutri-v33@ifpe.edu.br', 'NUTRICIONISTA', true)");
        executar("INSERT INTO cardapio_semanal (id, conteudo, atualizado_por) "
                + "VALUES (1, '{}', 'e1000000-0000-0000-0000-000000000001')");

        assertThatThrownBy(() -> executar("INSERT INTO cardapio_semanal (id, conteudo, atualizado_por) "
                + "VALUES (2, '{}', 'e1000000-0000-0000-0000-000000000001')"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_cardapio_semanal_linha_unica");
        assertThatThrownBy(() -> executar("INSERT INTO cardapio_semanal (id, conteudo, atualizado_por) "
                + "VALUES (1, 'nao e json', 'e1000000-0000-0000-0000-000000000001')"))
                .isInstanceOf(SQLException.class);
    }
}
