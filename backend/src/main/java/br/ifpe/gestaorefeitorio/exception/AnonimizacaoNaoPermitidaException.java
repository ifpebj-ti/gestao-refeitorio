package br.ifpe.gestaorefeitorio.exception;

public class AnonimizacaoNaoPermitidaException extends RuntimeException {
    public AnonimizacaoNaoPermitidaException(String mensagem) {
        super(mensagem);
    }
}
