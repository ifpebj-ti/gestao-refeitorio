package br.ifpe.gestaorefeitorio.service;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GeradorSenhaTest {

    private final GeradorSenha gerador = new GeradorSenha();

    @Test
    void deveGerarSenhaDe16CaracteresSoComOAlfabetoPermitido() {
        String senha = gerador.gerar();

        assertThat(senha).hasSize(GeradorSenha.TAMANHO);
        assertThat(senha.chars()).allMatch(c -> GeradorSenha.ALFABETO.indexOf(c) >= 0);
        assertThat(senha).doesNotContainAnyWhitespaces();
        assertThat(senha.getBytes(StandardCharsets.UTF_8)).hasSizeLessThanOrEqualTo(72);
    }

    @Test
    void naoDeveUsarCaracteresQueSeConfundemNaLeitura() {
        assertThat(GeradorSenha.ALFABETO).doesNotContain("0", "O", "1", "l", "I");
    }

    @Test
    void naoDeveRepetirSenhas() {
        Set<String> senhas = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            senhas.add(gerador.gerar());
        }

        assertThat(senhas).hasSize(1000);
    }
}
