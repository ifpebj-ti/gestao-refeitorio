package br.ifpe.gestaorefeitorio;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Validação do Flyway que o deploy roda antes de trocar os containers (scripts/deploy-remote.sh).
 * Um código de saída errado aqui deixaria subir uma versão com migration divergente da produção.
 */
@Testcontainers
class FlywayValidateMainTest {

    @Container
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private final ByteArrayOutputStream saida = new ByteArrayOutputStream();
    private final ByteArrayOutputStream erro = new ByteArrayOutputStream();

    @BeforeEach
    void migrarBancoLimpo() {
        Flyway flyway = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load();
        flyway.clean();
        flyway.migrate();
    }

    private Map<String, String> ambienteDoDeploy() {
        Map<String, String> ambiente = new HashMap<>();
        ambiente.put("DB_HOST", postgres.getHost());
        ambiente.put("DB_PORT", String.valueOf(postgres.getFirstMappedPort()));
        ambiente.put("DB_NAME", postgres.getDatabaseName());
        ambiente.put("DB_MIGRATION_USER", postgres.getUsername());
        ambiente.put("DB_MIGRATION_PASSWORD", postgres.getPassword());
        return ambiente;
    }

    private int validar(Map<String, String> ambiente) {
        return FlywayValidateMain.validar(ambiente::get,
                new PrintStream(saida, true, StandardCharsets.UTF_8),
                new PrintStream(erro, true, StandardCharsets.UTF_8));
    }

    @Test
    void deveDevolverZeroQuandoHistoricoEChecksumsConferem() {
        int codigo = validar(ambienteDoDeploy());

        assertThat(codigo).isZero();
        assertThat(saida.toString(StandardCharsets.UTF_8)).contains("validados");
        assertThat(erro.toString(StandardCharsets.UTF_8)).isEmpty();
    }

    @Test
    void deveDevolverUmQuandoChecksumDivergeSemImprimirCredenciais() throws Exception {
        try (var conexao = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             var comando = conexao.createStatement()) {
            comando.executeUpdate("UPDATE flyway_schema_history SET checksum = checksum + 1 WHERE version = '1'");
        }

        int codigo = validar(ambienteDoDeploy());

        assertThat(codigo).isEqualTo(1);
        assertThat(erro.toString(StandardCharsets.UTF_8))
                .contains("Falha na validação Flyway")
                .doesNotContain(postgres.getPassword());
        assertThat(saida.toString(StandardCharsets.UTF_8)).isEmpty();
    }

    // Sem usuário de migration (ou com ele em branco), usa o usuário da aplicação; porta e sslmode vazios usam o padrão.
    @Test
    void deveUsarUsuarioDaAplicacaoEPadroesQuandoVariaveisOpcionaisFaltamOuEstaoEmBranco() {
        Map<String, String> ambiente = ambienteDoDeploy();
        ambiente.remove("DB_MIGRATION_USER");
        ambiente.put("DB_MIGRATION_PASSWORD", " ");
        ambiente.put("DB_USER", postgres.getUsername());
        ambiente.put("DB_PASSWORD", postgres.getPassword());
        ambiente.put("DB_SSLMODE", "");

        assertThat(validar(ambiente)).isZero();
    }

    @Test
    void deveFalharSemNomeDoBanco() {
        Map<String, String> ambiente = ambienteDoDeploy();
        ambiente.remove("DB_NAME");

        assertThatThrownBy(() -> validar(ambiente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Variável obrigatória ausente: DB_NAME");
    }

    @Test
    void deveFalharComNomeDoBancoEmBranco() {
        Map<String, String> ambiente = ambienteDoDeploy();
        ambiente.put("DB_NAME", "  ");

        assertThatThrownBy(() -> validar(ambiente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Variável obrigatória ausente: DB_NAME");
    }

    @Test
    void deveFalharSemNenhumUsuarioDoBanco() {
        Map<String, String> ambiente = ambienteDoDeploy();
        ambiente.remove("DB_MIGRATION_USER");

        assertThatThrownBy(() -> validar(ambiente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Variável obrigatória ausente: DB_USER");
    }
}
