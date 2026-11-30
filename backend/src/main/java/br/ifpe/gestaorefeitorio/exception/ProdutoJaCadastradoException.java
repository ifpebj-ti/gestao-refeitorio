package br.ifpe.gestaorefeitorio.exception;

public class ProdutoJaCadastradoException extends RuntimeException {
    public ProdutoJaCadastradoException(String nomeExistente) {
        super("Já existe um produto com este nome: " + nomeExistente);
    }
}
