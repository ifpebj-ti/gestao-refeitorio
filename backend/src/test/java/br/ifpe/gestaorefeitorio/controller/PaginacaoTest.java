package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.exception.PaginacaoInvalidaException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaginacaoTest {

    private static final Map<String, String> CAMPOS = Map.of("nome", "nome", "criadoEm", "criadoEm");
    private static final Sort PADRAO = Sort.by("nome");

    @Test
    void semPageNemSizeNaoPagina() {
        assertThat(Paginacao.ler(null, null, "nome,desc", CAMPOS, PADRAO)).isEmpty();
    }

    @Test
    void devePreencherOsPadroesEDesempatarPeloId() {
        Pageable paginacao = Paginacao.ler(0, null, null, CAMPOS, PADRAO).orElseThrow();

        assertThat(paginacao.getPageNumber()).isZero();
        assertThat(paginacao.getPageSize()).isEqualTo(Paginacao.TAMANHO_PADRAO);
        assertThat(paginacao.getSort()).isEqualTo(Sort.by("nome").and(Sort.by("id")));
        assertThat(Paginacao.ler(null, 5, null, CAMPOS, PADRAO).orElseThrow().getPageNumber()).isZero();
    }

    @Test
    void deveLimitarOTamanhoAoMaximo() {
        assertThat(Paginacao.ler(0, 500, null, CAMPOS, PADRAO).orElseThrow().getPageSize())
                .isEqualTo(Paginacao.TAMANHO_MAXIMO);
    }

    @Test
    void deveAceitarOrdenacaoPermitidaComOuSemDirecao() {
        assertThat(Paginacao.ler(0, 10, "criadoEm,desc", CAMPOS, PADRAO).orElseThrow().getSort())
                .isEqualTo(Sort.by(Sort.Direction.DESC, "criadoEm").and(Sort.by("id")));
        assertThat(Paginacao.ler(0, 10, " nome ", CAMPOS, PADRAO).orElseThrow().getSort())
                .isEqualTo(Sort.by("nome").and(Sort.by("id")));
    }

    @Test
    void deveRecusarParametrosInvalidos() {
        assertThatThrownBy(() -> Paginacao.ler(-1, 10, null, CAMPOS, PADRAO))
                .isInstanceOf(PaginacaoInvalidaException.class).hasMessage("page não pode ser negativo");
        assertThatThrownBy(() -> Paginacao.ler(0, 0, null, CAMPOS, PADRAO))
                .isInstanceOf(PaginacaoInvalidaException.class).hasMessage("size precisa ser maior que zero");
        assertThatThrownBy(() -> Paginacao.ler(0, 10, "senhaHash", CAMPOS, PADRAO))
                .isInstanceOf(PaginacaoInvalidaException.class).hasMessage("sort só aceita: criadoEm, nome");
        assertThatThrownBy(() -> Paginacao.ler(0, 10, "nome,cima", CAMPOS, PADRAO))
                .isInstanceOf(PaginacaoInvalidaException.class);
        assertThatThrownBy(() -> Paginacao.ler(0, 10, "nome,asc,extra", CAMPOS, PADRAO))
                .isInstanceOf(PaginacaoInvalidaException.class);
    }

    @Test
    void sortEmBrancoUsaAOrdemPadrao() {
        assertThat(Paginacao.ler(0, 10, "   ", CAMPOS, PADRAO).orElseThrow().getSort())
                .isEqualTo(Sort.by("nome").and(Sort.by("id")));
    }
}
