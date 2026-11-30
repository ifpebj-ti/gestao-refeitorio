package br.ifpe.gestaorefeitorio.repository;

import br.ifpe.gestaorefeitorio.model.NomeProduto;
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
 * Banco em uso com produtos repetidos em outra grafia (#472): a V35 acerta os espaços, calcula a chave
 * igual à da aplicação, renomeia os duplicados com sufixo sem perder o histórico e passa a recusar repetição.
 */
@Testcontainers
class MigrationProdutoNomeUnicoV35Test {

    private static final String ORIGINAL = "f1000000-0000-0000-0000-000000000001";
    private static final String DUPLICADO = "f2000000-0000-0000-0000-000000000002";
    private static final String ESPACOS = "f3000000-0000-0000-0000-000000000003";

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

    @BeforeEach
    void bancoNaVersaoAnterior() {
        flyway(null).clean();
        flyway("34").migrate();
    }

    @Test
    void deveNormalizarRenomearDuplicadosEManterOHistorico() throws SQLException {
        executar("""
                INSERT INTO produtos (id, nome, categoria, unidade_medida, criado_em) VALUES
                    ('%s', 'Açúcar Cristal V35', 'Secos', 'kg', now() - interval '10 days'),
                    ('%s', ' ACUCAR   cristal v35 ', 'Secos', 'kg', now()),
                    ('%s', '  Farinha   de  Rosca V35 ', 'Secos', 'kg', now())
                """.formatted(ORIGINAL, DUPLICADO, ESPACOS));
        executar("""
                INSERT INTO usuarios (id, nome, email, perfil, ativo)
                VALUES ('e2000000-0000-0000-0000-000000000001', 'Nutri', 'nutri-v35@ifpe.edu.br', 'NUTRICIONISTA', true)
                """);
        executar("""
                INSERT INTO movimentacoes (produto_id, local_id, tipo, quantidade, data, origem, valor, responsavel_id)
                VALUES ('%s', (SELECT id FROM locais_armazenamento LIMIT 1), 'ENTRADA', 1, CURRENT_DATE, 'EXTERNA', 1,
                        'e2000000-0000-0000-0000-000000000001')
                """.formatted(DUPLICADO));

        flyway(null).migrate();

        assertThat(consultar("SELECT nome FROM produtos WHERE id = '" + ORIGINAL + "'")).isEqualTo("Açúcar Cristal V35");
        assertThat(consultar("SELECT nome FROM produtos WHERE id = '" + DUPLICADO + "'")).isEqualTo("ACUCAR cristal v35 (2)");
        assertThat(consultar("SELECT nome FROM produtos WHERE id = '" + ESPACOS + "'")).isEqualTo("Farinha de Rosca V35");
        // A chave calculada pelo banco é a mesma que a aplicação calcula.
        assertThat(consultar("SELECT nome_normalizado FROM produtos WHERE id = '" + ORIGINAL + "'"))
                .isEqualTo(NomeProduto.chave("Açúcar Cristal V35"));
        assertThat(consultar("SELECT count(*) FROM movimentacoes WHERE produto_id = '" + DUPLICADO + "'")).isEqualTo("1");
    }

    @Test
    void indiceDeveRecusarProdutoComAMesmaChave() throws SQLException {
        flyway(null).migrate();
        executar("INSERT INTO produtos (nome, nome_normalizado, categoria, unidade_medida) "
                + "VALUES ('Fubá V35', 'fuba v35', 'Secos', 'kg')");

        assertThatThrownBy(() -> executar("INSERT INTO produtos (nome, nome_normalizado, categoria, unidade_medida) "
                + "VALUES ('FUBA v35', 'fuba v35', 'Secos', 'kg')"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_produtos_nome_normalizado");
    }
}
