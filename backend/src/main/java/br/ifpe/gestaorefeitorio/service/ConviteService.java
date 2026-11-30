package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.model.Usuario;

public interface ConviteService {

    /**
     * Envia o e-mail de convite com o link de login do sistema (#208), para conta que entra pelo Google.
     *
     * @throws br.ifpe.gestaorefeitorio.exception.EnvioEmailException se o SMTP falhar;
     *         o cadastro trata a falha e o reenvio deixa subir (503).
     */
    void enviarConvite(Usuario usuario);

    /**
     * Envia o convite de conta local com a senha gerada pelo sistema (#462). A senha só existe neste e-mail:
     * o banco guarda apenas o hash.
     *
     * @throws br.ifpe.gestaorefeitorio.exception.EnvioEmailException se o SMTP falhar.
     */
    void enviarConviteContaLocal(Usuario usuario, String senhaInicial);

    /**
     * Envia a senha nova gerada na redefinição pelo ADMIN (#463).
     *
     * @throws br.ifpe.gestaorefeitorio.exception.EnvioEmailException se o SMTP falhar.
     */
    void enviarSenhaRedefinida(Usuario usuario, String senhaNova);
}
