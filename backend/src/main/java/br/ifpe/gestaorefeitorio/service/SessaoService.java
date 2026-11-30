package br.ifpe.gestaorefeitorio.service;

public interface SessaoService {

    /**
     * Encerra só a sessão deste token (#460): os outros aparelhos da mesma conta continuam logados.
     * Token inválido, expirado ou sem jti (emitido antes da #460) não tem o que revogar e é ignorado.
     */
    void encerrar(String token);

    /** Apaga os registros de tokens revogados que já expiraram; devolve quantos saíram. */
    int limparRevogadosExpirados();
}
