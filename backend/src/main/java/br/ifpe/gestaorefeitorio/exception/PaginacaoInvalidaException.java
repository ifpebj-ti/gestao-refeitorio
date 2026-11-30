package br.ifpe.gestaorefeitorio.exception;

public class PaginacaoInvalidaException extends RuntimeException {
    public PaginacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
