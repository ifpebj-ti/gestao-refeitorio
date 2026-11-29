package br.ifpe.gestaorefeitorio.repository;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Simula um banco em uso com cardápios recadastrados e produto repetido no mesmo cardápio (#476),
 * e confere o que a V31 faz: mantém o cardápio mais recente, soma os itens repetidos e passa a
 * recusar as duas duplicidades. Só Flyway + JDBC, sem contexto Spring.
 */
@Testcontainers
class MigrationCardapioV31Test {

    private static final String ALMOCO_ANTIGO = "a1000000-0000-0000-0000-000000000001";
    private static final String ALMOCO_RECADASTRADO = "a2000000-0000-0000-0000-000000000002";
    private static final String JANTAR = "a3000000-0000-0000-0000-000000000003";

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

    private void executar(String comando) throws SQLException {
        try (Connection conexao = conexao(); Statement sql = conexao.createStatement()) {
            sql.executeUpdate(comando);
        }
    }

    private String consultar(String consulta) throws SQLException {
        try (Connection conexao = conexao();
             Statement sql = conexao.createStatement();
             ResultSet resultado = sql.executeQuery(consulta)) {
            return resultado.next() ? resultado.getString(1) : null;
        }
    }

    private static final String PRODUTO = "(SELECT id FROM produtos ORDER BY nome LIMIT 1)";
    private static final String OUTRO_PRODUTO = "(SELECT id FROM produtos ORDER BY nome OFFSET 1 LIMIT 1)";

    @BeforeEach
    void bancoNaVersaoAnterior() {
        flyway(null).clean();
        flyway("30").migrate();
    }

    @Test
    void deveManterOCardapioMaisRecenteESomarItensRepetidos() throws SQLException {
        executar("""
                INSERT INTO cardapios (id, refeicao, data, pessoas_estimadas, criado_em) VALUES
                    ('%s', 'Almoço', '2026-03-02', 30, now() - interval '2 days'),
                    ('%s', ' almoço ', '2026-03-02', 40, now()),
                    ('%s', 'Jantar', '2026-03-02', 20, now())
                """.formatted(ALMOCO_ANTIGO, ALMOCO_RECADASTRADO, JANTAR));
        executar("""
                INSERT INTO itens_cardapio (cardapio_id, produto_id, quantidade_por_pessoa) VALUES
                    ('%1$s', %4$s, 0.500),
                    ('%2$s', %4$s, 0.100),
                    ('%2$s', %4$s, 0.200),
                    ('%2$s', %5$s, 0.050),
                    ('%3$s', %4$s, 0.300)
                """.formatted(ALMOCO_ANTIGO, ALMOCO_RECADASTRADO, JANTAR, PRODUTO, OUTRO_PRODUTO));

        flyway(null).migrate();

        assertThat(consultar("SELECT count(*) FROM cardapios WHERE id = '" + ALMOCO_ANTIGO + "'")).isEqualTo("0");
        assertThat(consultar("SELECT count(*) FROM itens_cardapio WHERE cardapio_id = '" + ALMOCO_ANTIGO + "'"))
                .isEqualTo("0");
        // O recadastrado fica, com o produto repetido virando um item só (0,100 + 0,200).
        assertThat(consultar("SELECT count(*) FROM itens_cardapio WHERE cardapio_id = '" + ALMOCO_RECADASTRADO + "'"))
                .isEqualTo("2");
        assertThat(new BigDecimal(consultar("SELECT quantidade_por_pessoa FROM itens_cardapio WHERE cardapio_id = '"
                + ALMOCO_RECADASTRADO + "' AND produto_id = " + PRODUTO)))
                .isEqualByComparingTo("0.300");
        // Outra refeição na mesma data não é duplicado.
        assertThat(consultar("SELECT count(*) FROM itens_cardapio WHERE cardapio_id = '" + JANTAR + "'")).isEqualTo("1");
    }

    @Test
    void deveRecusarCardapioRepetidoEProdutoRepetidoDepoisDaMigration() throws SQLException {
        flyway(null).migrate();
        executar("INSERT INTO cardapios (id, refeicao, data, pessoas_estimadas) VALUES ('"
                + JANTAR + "', 'Jantar', '2026-03-02', 20)");
        executar("INSERT INTO itens_cardapio (cardapio_id, produto_id, quantidade_por_pessoa) VALUES ('"
                + JANTAR + "', " + PRODUTO + ", 0.100)");

        assertThatThrownBy(() -> executar(
                "INSERT INTO cardapios (refeicao, data, pessoas_estimadas) VALUES (' JANTAR', '2026-03-02', 10)"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_cardapios_data_refeicao");
        assertThatThrownBy(() -> executar("INSERT INTO itens_cardapio (cardapio_id, produto_id, quantidade_por_pessoa) "
                + "VALUES ('" + JANTAR + "', " + PRODUTO + ", 0.200)"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_itens_cardapio_produto");
    }
}
