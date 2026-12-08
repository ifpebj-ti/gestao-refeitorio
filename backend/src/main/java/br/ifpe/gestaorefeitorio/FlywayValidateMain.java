package br.ifpe.gestaorefeitorio;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;

import java.io.PrintStream;
import java.util.function.UnaryOperator;

/**
 * Validação isolada usada pelo deploy antes da troca dos containers.
 * Não inicializa o Spring, não executa migrations e não imprime credenciais.
 */
public final class FlywayValidateMain {

    private FlywayValidateMain() {
    }

    public static void main(String[] args) {
        System.exit(validar(System::getenv, System.out, System.err));
    }

    /**
     * Valida o histórico e os checksums das migrations no banco indicado pelo ambiente.
     * Devolve o código de saída do processo: 0 se está tudo certo, 1 se a validação falhou.
     * Sem DB_NAME ou sem usuário e senha do banco, lança {@link IllegalStateException}.
     */
    static int validar(UnaryOperator<String> ambiente, PrintStream saida, PrintStream erro) {
        String host = env(ambiente, "DB_HOST", "db");
        String port = env(ambiente, "DB_PORT", "5432");
        String database = required(ambiente, "DB_NAME");
        String sslMode = env(ambiente, "DB_SSLMODE", "prefer");
        String user = envOrFallback(ambiente, "DB_MIGRATION_USER", "DB_USER");
        String password = envOrFallback(ambiente, "DB_MIGRATION_PASSWORD", "DB_PASSWORD");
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
            saida.println("Histórico e checksums das migrations Flyway validados.");
            return 0;
        } catch (FlywayException exception) {
            erro.println("Falha na validação Flyway: histórico, checksum ou migration inválida.");
            erro.println(exception.getMessage());
            return 1;
        }
    }

    private static String env(UnaryOperator<String> ambiente, String name, String fallback) {
        String value = ambiente.apply(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String required(UnaryOperator<String> ambiente, String name) {
        String value = ambiente.apply(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Variável obrigatória ausente: " + name);
        }
        return value;
    }

    private static String envOrFallback(UnaryOperator<String> ambiente, String preferred, String fallback) {
        String value = ambiente.apply(preferred);
        return value == null || value.isBlank() ? required(ambiente, fallback) : value;
    }
}
