package br.ifpe.gestaorefeitorio.exception;

import java.time.LocalDate;

public class CardapioJaCadastradoException extends RuntimeException {
    public CardapioJaCadastradoException(LocalDate data, String refeicao) {
        super("Já existe cardápio de " + refeicao + " para " + data + ". Edite o cardápio existente.");
    }
}
