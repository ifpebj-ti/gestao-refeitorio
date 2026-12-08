package br.ifpe.gestaorefeitorio;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;

/**
 * Validação isolada usada pelo deploy antes da troca dos containers.
 * Não inicializa o Spring, não executa migrations e não imprime credenciais.
 */
public final class FlywayValidateMain {

    private FlywayValidateMain() {
    }

    public static void main(String[] args) {
        String host = env("DB_HOST", "db");
        String port = env("DB_PORT", "5432");
        String database = required("DB_NAME");
        String sslMode = env("DB_SSLMODE", "prefer");
        String user = envOrFallback("DB_MIGRATION_USER", "DB_USER");
        String password = envOrFallback("DB_MIGRATION_PASSWORD", "DB_PASSWORD");
        String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + database
                + "?sslmode=" + sslMode;

        try {
            Flyway.configure()
                    .dataSource(jdbcUrl, user, password)
                    .locations("classpath:db/migration")
                    .validateMigrationNaming(true)
                    // O preflight deve validar o histórico aplicado sem bloquear migrations novas.
                    .ignoreMigrationPatterns("*:pending")
                    .load()
                    .validate();
            System.out.println("Histórico e checksums das migrations Flyway validados.");
        } catch (FlywayException exception) {
            System.err.println("Falha na validação Flyway: histórico, checksum ou migration inválida.");
            System.err.println(exception.getMessage());
            System.exit(1);
        }
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Variável obrigatória ausente: " + name);
        }
        return value;
    }

    private static String envOrFallback(String preferred, String fallback) {
        String value = System.getenv(preferred);
        return value == null || value.isBlank() ? required(fallback) : value;
    }
}
