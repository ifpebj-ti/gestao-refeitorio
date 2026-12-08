package br.ifpe.gestaorefeitorio.repository;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class FlywayValidationIntegrationTest {

    private static final int CHECKSUM_V4_PRODUCAO = -1182834599;

    @Container
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @TempDir
    Path migrationsInvalidas;

    private Flyway flyway(String... locations) {
        return Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations(locations)
                .cleanDisabled(false)
                .validateMigrationNaming(true)
                .load();
    }

    @BeforeEach
    void limparBanco() {
        flyway("classpath:db/migration").clean();
    }

    @Test
    void deveValidarTodasAsMigrationsEmPostgresDescartavel() {
        Flyway flyway = flyway("classpath:db/migration");
        flyway.migrate();

        assertThatNoException().isThrownBy(flyway::validate);
    }

    // Checksum gravado em produção para a V4 (#547). Editar uma migration já aplicada trava o deploy.
    @Test
    void migrationV4DeveManterOChecksumAplicadoEmProducao() {
        MigrationInfo v4 = Arrays.stream(flyway("classpath:db/migration").info().all())
                .filter(migration -> "4".equals(migration.getVersion().getVersion()))
                .findFirst()
                .orElseThrow();

        assertThat(v4.getChecksum()).isEqualTo(CHECKSUM_V4_PRODUCAO);
    }

    @Test
    void deveRejeitarChecksumDivergente() throws Exception {
        Flyway flyway = flyway("classpath:db/migration");
        flyway.migrate();

        try (var connection = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    UPDATE flyway_schema_history
                       SET checksum = checksum + 1
                     WHERE version = '1'
                    """);
        }

        assertThatThrownBy(flyway::validate)
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("checksum");
    }

    @Test
    void deveRejeitarMigrationComSqlInvalido() throws IOException {
        Files.writeString(
                migrationsInvalidas.resolve("V999__migration_invalida.sql"),
                "COMANDO SQL INVALIDO;"
        );
        Flyway flyway = flyway(
                "classpath:db/migration",
                "filesystem:" + migrationsInvalidas.toAbsolutePath()
        );

        assertThatThrownBy(flyway::migrate)
                .isInstanceOf(FlywayException.class);
    }
}
