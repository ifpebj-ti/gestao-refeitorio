package br.ifpe.gestaorefeitorio.repository;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.DriverManager;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class PostgresLeastPrivilegeIntegrationTest {
    @Container
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void runtimePodeOperarDadosMasNaoPodeExecutarDdl() throws Exception {
        try (var admin = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             var sql = admin.createStatement()) {
            sql.execute("CREATE ROLE migration_test LOGIN PASSWORD 'migration-secret'");
            sql.execute("CREATE ROLE runtime_test LOGIN PASSWORD 'runtime-secret'");
            sql.execute("ALTER SCHEMA public OWNER TO migration_test");
            sql.execute("SET ROLE migration_test");
            sql.execute("CREATE TABLE privilege_probe (id integer primary key, value text)");
            sql.execute("GRANT USAGE ON SCHEMA public TO runtime_test");
            sql.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON privilege_probe TO runtime_test");
            sql.execute("RESET ROLE");
        }

        String url = postgres.getJdbcUrl();
        try (var runtime = DriverManager.getConnection(url, "runtime_test", "runtime-secret")) {
            assertThatNoException().isThrownBy(() -> {
                try (var sql = runtime.createStatement()) {
                    sql.executeUpdate("INSERT INTO privilege_probe VALUES (1, 'ok')");
                }
            });
            assertThatThrownBy(() -> {
                try (var sql = runtime.createStatement()) {
                    sql.execute("CREATE TABLE ddl_negado (id integer)");
                }
            }).isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
        }
    }
}
