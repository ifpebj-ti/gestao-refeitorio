package br.ifpe.gestaorefeitorio.exception;

public class UsuarioAnonimizadoException extends RuntimeException {
    public UsuarioAnonimizadoException() {
        super("A conta foi anonimizada e não pode mais ser alterada nem reativada");
    }
}
