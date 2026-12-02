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
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V37 (#547): num banco igual ao de produção, em que a V4 original gerou UUIDs aleatórios, os locais padrão passam
 * para os UUIDs fixos e as movimentações continuam ligadas ao mesmo local.
 */
@Testcontainers
class MigrationLocaisArmazenamentoV37Test {

    private static final String DESPENSA = "eddeb319-7af8-4d68-bd88-8a739c968c74";
    private static final String CONGELADOS = "e10aa4e1-9b74-4791-8b01-1a8efd93af8c";
    private static final String NUTRICIONISTA = "e3700000-0000-0000-0000-000000000001";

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

    private Map<String, String> locaisPorNome() throws SQLException {
        Map<String, String> locais = new LinkedHashMap<>();
        try (Connection conexao = conexao();
             Statement sql = conexao.createStatement();
             ResultSet resultado = sql.executeQuery("SELECT id, nome FROM locais_armazenamento ORDER BY nome")) {
            while (resultado.next()) {
                locais.put(resultado.getString("nome"), resultado.getString("id"));
            }
        }
        return locais;
    }

    @BeforeEach
    void bancoNaVersaoAnterior() {
        flyway(null).clean();
        flyway("36").migrate();
    }

    @Test
    void deveLevarOsLocaisDeProducaoParaOsUuidsFixosMantendoAsMovimentacoes() throws SQLException {
        String despensaAntiga = locaisPorNome().get("Despensa");
        assertThat(despensaAntiga).isNotEqualTo(DESPENSA);
        executar("""
                INSERT INTO usuarios (id, nome, email, perfil, ativo)
                VALUES ('%s', 'Nutri', 'nutri-v37@ifpe.edu.br', 'NUTRICIONISTA', true)
                """.formatted(NUTRICIONISTA));
        executar("""
                INSERT INTO movimentacoes (produto_id, local_id, tipo, quantidade, data, origem, valor, responsavel_id)
                VALUES ((SELECT id FROM produtos LIMIT 1), '%s', 'ENTRADA', 1, CURRENT_DATE, 'EXTERNA', 1, '%s')
                """.formatted(despensaAntiga, NUTRICIONISTA));

        flyway(null).migrate();

        assertThat(locaisPorNome()).containsExactly(
                Map.entry("Congelados/Refrigerados", CONGELADOS),
                Map.entry("Despensa", DESPENSA));
        assertThat(consultar("SELECT local_id FROM movimentacoes")).isEqualTo(DESPENSA);
    }

    @Test
    void naoDeveAlterarNadaQuandoOsLocaisJaTemOsUuidsFixos() throws SQLException {
        executar("DELETE FROM locais_armazenamento");
        executar("INSERT INTO locais_armazenamento (id, nome) VALUES ('" + DESPENSA + "', 'Despensa'), ('"
                + CONGELADOS + "', 'Congelados/Refrigerados')");

        flyway(null).migrate();

        assertThat(locaisPorNome()).containsExactly(
                Map.entry("Congelados/Refrigerados", CONGELADOS),
                Map.entry("Despensa", DESPENSA));
    }

    @Test
    void naoDeveFalharQuandoOUuidFixoJaEUsadoPorOutroLocal() throws SQLException {
        String despensaAntiga = locaisPorNome().get("Despensa");
        executar("INSERT INTO locais_armazenamento (id, nome) VALUES ('" + DESPENSA + "', 'Despensa Principal')");

        flyway(null).migrate();

        assertThat(locaisPorNome()).containsExactly(
                Map.entry("Congelados/Refrigerados", CONGELADOS),
                Map.entry("Despensa", despensaAntiga),
                Map.entry("Despensa Principal", DESPENSA));
    }
}
