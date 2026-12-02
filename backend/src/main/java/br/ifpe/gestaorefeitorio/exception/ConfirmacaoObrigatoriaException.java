package br.ifpe.gestaorefeitorio.exception;

public class ConfirmacaoObrigatoriaException extends RuntimeException {
    public ConfirmacaoObrigatoriaException() {
        super("Operação destrutiva: confirme enviando confirmacao=true");
    }
}
