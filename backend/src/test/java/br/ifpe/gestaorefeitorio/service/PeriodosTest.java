package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.PeriodoInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PeriodosTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 1);

    private static LocalDate d(String data) {
        return LocalDate.parse(data);
    }

    @Test
    void consultaDeveAceitarAte366DiasDentroDaFaixa() {
        assertThatCode(() -> Periodos.validarConsulta(d("2024-01-01"), d("2024-12-31"), HOJE)).doesNotThrowAnyException();
        assertThatCode(() -> Periodos.validarConsulta(d("2026-06-01"), d("2026-06-01"), HOJE)).doesNotThrowAnyException();
    }

    @Test
    void consultaDeveRecusarUmDiaAlemDe366() {
        // 2025 não é bissexto: 01/01/2025 a 01/01/2026 já são 366 dias contando as duas pontas.
        assertThatCode(() -> Periodos.validarConsulta(d("2025-01-01"), d("2026-01-01"), HOJE)).doesNotThrowAnyException();
        assertThatThrownBy(() -> Periodos.validarConsulta(d("2025-01-01"), d("2026-01-02"), HOJE))
                .isInstanceOf(PeriodoInvalidoException.class)
                .hasMessage("O período pode ter no máximo 366 dias");
    }

    @Test
    void faixaDeveIrDe2020AteOFimDoAnoSeguinte() {
        assertThatCode(() -> Periodos.validarConsulta(d("2020-01-01"), d("2020-01-31"), HOJE)).doesNotThrowAnyException();
        assertThatCode(() -> Periodos.validarConsulta(d("2027-12-01"), d("2027-12-31"), HOJE)).doesNotThrowAnyException();

        assertThatThrownBy(() -> Periodos.validarConsulta(d("2019-12-31"), d("2020-01-31"), HOJE))
                .isInstanceOf(PeriodoInvalidoException.class)
                .hasMessage("As datas devem estar entre 01/01/2020 e 31/12/2027");
        assertThatThrownBy(() -> Periodos.validarConsulta(d("2027-12-31"), d("2028-01-01"), HOJE))
                .isInstanceOf(PeriodoInvalidoException.class);
    }

    @Test
    void fimAntesDoInicioContinuaRecusado() {
        assertThatThrownBy(() -> Periodos.validarConsulta(d("2026-01-31"), d("2026-01-01"), HOJE))
                .isInstanceOf(PeriodoInvalidoException.class)
                .hasMessage("Data final não pode ser anterior à data inicial");
    }

    @Test
    void filtroDeveAceitarDatasNulasEIntervaloLongo() {
        assertThatCode(() -> Periodos.validarFiltro(null, null, HOJE)).doesNotThrowAnyException();
        assertThatCode(() -> Periodos.validarFiltro(d("2021-01-01"), null, HOJE)).doesNotThrowAnyException();
        assertThatCode(() -> Periodos.validarFiltro(d("2020-01-01"), d("2026-12-01"), HOJE)).doesNotThrowAnyException();

        assertThatThrownBy(() -> Periodos.validarFiltro(null, d("3000-01-01"), HOJE))
                .isInstanceOf(PeriodoInvalidoException.class);
    }
}
