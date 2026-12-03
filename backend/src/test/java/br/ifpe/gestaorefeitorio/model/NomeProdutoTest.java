package br.ifpe.gestaorefeitorio.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NomeProdutoTest {

    @Test
    void exibicaoDeveTirarEspacosDasPontasERepetidosMantendoAcentosEMaiusculas() {
        assertThat(NomeProduto.exibicao("  Açúcar   Mascavo \t")).isEqualTo("Açúcar Mascavo");
        assertThat(NomeProduto.exibicao(null)).isNull();
    }

    @Test
    void chaveDeveIgualarVariacoesDeMaiusculasAcentosEEspacos() {
        String chave = NomeProduto.chave("Açúcar Mascavo");

        assertThat(chave).isEqualTo("acucar mascavo");
        assertThat(NomeProduto.chave(" ACUCAR   mascavo ")).isEqualTo(chave);
        assertThat(NomeProduto.chave("açucar MASCAVO")).isEqualTo(chave);
        assertThat(NomeProduto.chave("Pão de Ló")).isEqualTo("pao de lo");
        assertThat(NomeProduto.chave("Nhoque")).isNotEqualTo(NomeProduto.chave("Ñoque"))
                .as("ñ vira n, então são chaves diferentes só pela letra h");
    }

    @Test
    void tabelasDeAcentoDevemTerOMesmoTamanho() {
        assertThat(NomeProduto.COM_ACENTO).hasSameSizeAs(NomeProduto.SEM_ACENTO);
    }

    @Test
    void nomeNuloContinuaNulo() {
        assertThat(NomeProduto.exibicao(null)).isNull();
        assertThat(NomeProduto.chave(null)).isNull();
    }
}
