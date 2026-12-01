package br.ifpe.gestaorefeitorio.exception;

public class ProdutoRepetidoNoCardapioException extends RuntimeException {
    public ProdutoRepetidoNoCardapioException() {
        super("itens não pode repetir o mesmo produto: informe a quantidade por pessoa uma vez só");
    }
}
