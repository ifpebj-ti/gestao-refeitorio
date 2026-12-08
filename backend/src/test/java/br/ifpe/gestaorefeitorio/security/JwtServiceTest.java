package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class JwtServiceTest {

    private static final long DOZE_HORAS_MS = 43200000L;
    private static final long VINTE_E_QUATRO_HORAS_MS = 86400000L;

    private JwtService jwtService;
    private final String secret = "chave-secreta-para-testes-unitarios-deve-ter-pelo-menos-32-chars";

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(secret, VINTE_E_QUATRO_HORAS_MS, DOZE_HORAS_MS);
    }

    private Usuario usuario(Perfil perfil, int versaoSessao) {
        Usuario usuario = new Usuario();
        usuario.setEmail(perfil.name().toLowerCase() + "@ifpe.edu.br");
        usuario.setPerfil(perfil);
        for (int i = 0; i < versaoSessao; i++) {
            usuario.encerrarTodasAsSessoes();
        }
        return usuario;
    }

    @Test
    void deveGerarTokenValidoParaPerfilCozinha() {
        String token = jwtService.gerarToken("cozinha@ifpe.edu.br", "COZINHA");
        assertThat(jwtService.tokenValido(token)).isTrue();
        assertThat(jwtService.extrairEmail(token)).isEqualTo("cozinha@ifpe.edu.br");
    }

    @Test
    void deveGerarTokenValidoParaPerfilNutricionista() {
        String token = jwtService.gerarToken("nutri@ifpe.edu.br", "NUTRICIONISTA");
        assertThat(jwtService.tokenValido(token)).isTrue();
        assertThat(jwtService.extrairEmail(token)).isEqualTo("nutri@ifpe.edu.br");
    }

    // Revogação de sessões (#460).
    @Test
    void tokenDeLoginDeveLevarIdProprioEOContadorDeSessaoDoUsuario() {
        Usuario usuario = usuario(Perfil.NUTRICIONISTA, 3);

        JwtService.TokenJwt primeiro = jwtService.ler(jwtService.gerarToken(usuario)).orElseThrow();
        JwtService.TokenJwt segundo = jwtService.ler(jwtService.gerarToken(usuario)).orElseThrow();

        assertThat(primeiro.email()).isEqualTo("nutricionista@ifpe.edu.br");
        assertThat(primeiro.versaoSessao()).isEqualTo(3);
        assertThat(primeiro.jti()).isNotNull().isNotEqualTo(segundo.jti());
    }

    @Test
    void sessaoDaCozinhaDeveDurar12HorasEAsDemais24() {
        assertThat(jwtService.validadePara("COZINHA")).isEqualTo(Duration.ofHours(12));
        assertThat(jwtService.validadePara("NUTRICIONISTA")).isEqualTo(Duration.ofHours(24));
        assertThat(jwtService.validadePara("ADMIN")).isEqualTo(Duration.ofHours(24));

        Instant expiraEm = jwtService.ler(jwtService.gerarToken(usuario(Perfil.COZINHA, 0))).orElseThrow().expiraEm();
        assertThat(expiraEm).isCloseTo(Instant.now().plus(Duration.ofHours(12)), within(Duration.ofSeconds(5)));
    }

    // Tokens emitidos antes da #460 não têm jti nem contador e continuam valendo até expirar.
    @Test
    void tokenAntigoSemIdNemContadorDeveSerLidoComContadorZero() {
        String antigo = Jwts.builder()
                .subject("antigo@ifpe.edu.br")
                .claim("perfil", "COZINHA")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        JwtService.TokenJwt lido = jwtService.ler(antigo).orElseThrow();

        assertThat(lido.jti()).isNull();
        assertThat(lido.versaoSessao()).isZero();
    }

    @Test
    void tokenInvalidoNaoDeveSerLido() {
        assertThat(jwtService.ler("nao-e-um-jwt")).isEmpty();
        JwtService outraChave = new JwtService("outra-chave-secreta-com-pelo-menos-32-caracteres!", 1000L, 1000L);
        assertThat(jwtService.ler(outraChave.gerarToken("a@ifpe.edu.br", "ADMIN"))).isEmpty();
    }

    @Test
    void deveRecusarSegredoEmBranco() {
        assertThatThrownBy(() -> new JwtService("   ", VINTE_E_QUATRO_HORAS_MS, DOZE_HORAS_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void deveRecusarSegredoAusente() {
        assertThatThrownBy(() -> new JwtService(null, VINTE_E_QUATRO_HORAS_MS, DOZE_HORAS_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void deveRecusarSegredoComMenosDe32Bytes() {
        assertThatThrownBy(() -> new JwtService("segredo-curto", VINTE_E_QUATRO_HORAS_MS, DOZE_HORAS_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("256 bits");
    }
}
