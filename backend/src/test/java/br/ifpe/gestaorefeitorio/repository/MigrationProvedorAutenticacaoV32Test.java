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
 * Classificação das contas existentes pela V32 (#464): quem já tem senha vira LOCAL, as demais ficam GOOGLE,
 * e o banco passa a recusar conta do Google com senha. Só Flyway + JDBC, sem contexto Spring.
 */
@Testcontainers
class MigrationProvedorAutenticacaoV32Test {

    private static final String COM_SENHA = "d1000000-0000-0000-0000-000000000001";
    private static final String SEM_SENHA = "d2000000-0000-0000-0000-000000000002";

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

    private void executar(String comando) throws SQLException {
        try (Connection conexao = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword());
             Statement sql = conexao.createStatement()) {
            sql.executeUpdate(comando);
        }
    }

    private String provedorDe(String id) throws SQLException {
        try (Connection conexao = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword());
             Statement sql = conexao.createStatement();
             ResultSet resultado = sql.executeQuery(
                     "SELECT provedor_autenticacao FROM usuarios WHERE id = '" + id + "'")) {
            return resultado.next() ? resultado.getString(1) : null;
        }
    }

    @BeforeEach
    void bancoNaVersaoAnterior() {
        flyway(null).clean();
        flyway("31").migrate();
    }

    @Test
    void deveClassificarComoLocalQuemJaTemSenhaEComoGoogleOsDemais() throws SQLException {
        executar("""
                INSERT INTO usuarios (id, nome, email, perfil, ativo, senha_hash) VALUES
                    ('%s', 'Testador', 'testador@ifpe.edu.br', 'COZINHA', true, '$2a$10$hashqualquer'),
                    ('%s', 'Nutri', 'nutri@ifpe.edu.br', 'NUTRICIONISTA', true, null)
                """.formatted(COM_SENHA, SEM_SENHA));

        flyway(null).migrate();

        assertThat(provedorDe(COM_SENHA)).isEqualTo("LOCAL");
        assertThat(provedorDe(SEM_SENHA)).isEqualTo("GOOGLE");
    }

    @Test
    void deveRecusarContaDoGoogleComSenhaEProvedorDesconhecido() throws SQLException {
        flyway(null).migrate();

        assertThatThrownBy(() -> executar("INSERT INTO usuarios (nome, email, perfil, ativo, senha_hash) "
                + "VALUES ('Google', 'g@ifpe.edu.br', 'COZINHA', true, 'hash')"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_usuarios_senha_so_local");
        assertThatThrownBy(() -> executar("INSERT INTO usuarios (nome, email, perfil, ativo, provedor_autenticacao) "
                + "VALUES ('Outro', 'o@ifpe.edu.br', 'COZINHA', true, 'FACEBOOK')"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_usuarios_provedor");

        executar("INSERT INTO usuarios (nome, email, perfil, ativo, senha_hash, provedor_autenticacao) "
                + "VALUES ('Local', 'l@ifpe.edu.br', 'COZINHA', true, 'hash', 'LOCAL')");
    }
}
