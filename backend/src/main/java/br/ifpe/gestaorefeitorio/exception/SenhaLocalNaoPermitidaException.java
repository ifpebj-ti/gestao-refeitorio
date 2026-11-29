package br.ifpe.gestaorefeitorio.exception;

public class SenhaLocalNaoPermitidaException extends RuntimeException {
    public SenhaLocalNaoPermitidaException() {
        super("Esta conta entra pelo Google e não pode ter senha local");
    }
}
