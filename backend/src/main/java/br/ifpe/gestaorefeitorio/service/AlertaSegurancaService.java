package br.ifpe.gestaorefeitorio.service;

public interface AlertaSegurancaService {

    /**
     * Avisa por e-mail os ADMINs ativos que uma conta foi bloqueada por tentativas vindas de vários IPs (#507).
     * No máximo um aviso por conta por hora. Falha de e-mail só vai para o log: o login não pode depender do SMTP.
     */
    void avisarContaBloqueada(String email);
}
