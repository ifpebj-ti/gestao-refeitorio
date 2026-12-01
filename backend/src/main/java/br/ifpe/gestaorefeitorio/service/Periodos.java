package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.PeriodoInvalidoException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Regras de período das consultas (#478), num lugar só em vez de repetidas em cada service.
 * Datas absurdas (ano 1900, 3000) e intervalos enormes viravam consultas e exportações pesadas sem sentido.
 */
public final class Periodos {

    /** Antes disso o sistema não existia; nenhuma consulta precisa ir além. */
    static final LocalDate DATA_MINIMA = LocalDate.of(2020, 1, 1);
    /** Mesmo limite da tela de relatórios do front (#451): 12 meses, contando um ano bissexto. */
    static final int MAXIMO_DIAS = 366;

    private static final ZoneId FUSO = ZoneId.of("America/Recife");
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Periodos() {
    }

    /** Relatórios e projeções: as duas datas, dentro da faixa aceita e com no máximo 366 dias. */
    public static void validarConsulta(LocalDate dataInicio, LocalDate dataFim) {
        validarConsulta(dataInicio, dataFim, LocalDate.now(FUSO));
    }

    static void validarConsulta(LocalDate dataInicio, LocalDate dataFim, LocalDate hoje) {
        validarFiltro(dataInicio, dataFim, hoje);
        // dias corridos incluindo as duas pontas: 01/01 a 31/12 de um ano bissexto são 366 dias.
        long dias = ChronoUnit.DAYS.between(dataInicio, dataFim) + 1;
        if (dias > MAXIMO_DIAS) {
            throw new PeriodoInvalidoException("O período pode ter no máximo " + MAXIMO_DIAS + " dias");
        }
    }

    /** Filtros opcionais (listagem de notas): só confere as datas informadas, sem limite de intervalo. */
    public static void validarFiltro(LocalDate dataInicio, LocalDate dataFim) {
        validarFiltro(dataInicio, dataFim, LocalDate.now(FUSO));
    }

    static void validarFiltro(LocalDate dataInicio, LocalDate dataFim, LocalDate hoje) {
        // Até o fim do ano seguinte: o cardápio é planejado com antecedência.
        LocalDate dataMaxima = LocalDate.of(hoje.getYear() + 1, 12, 31);
        for (LocalDate data : new LocalDate[] { dataInicio, dataFim }) {
            if (data != null && (data.isBefore(DATA_MINIMA) || data.isAfter(dataMaxima))) {
                throw new PeriodoInvalidoException("As datas devem estar entre " + DATA_MINIMA.format(FORMATO)
                        + " e " + dataMaxima.format(FORMATO));
            }
        }
        if (dataInicio != null && dataFim != null && dataFim.isBefore(dataInicio)) {
            throw new PeriodoInvalidoException();
        }
    }
}
