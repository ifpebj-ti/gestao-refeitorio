package br.ifpe.gestaorefeitorio.service;

/**
 * Bloqueio temporário de login local após tentativas erradas seguidas (#365), em dois níveis (#507):
 * por e-mail e IP, para quem erra de um IP não travar o dono da conta entrando de outro; e por e-mail em todos
 * os IPs, com limite maior, contra tentativas espalhadas em muitos endereços.
 */
public interface TentativasLoginService {

    enum ResultadoFalha {
        /** Falha contada, sem bloquear. */
        CONTADA,
        /** Esta falha bloqueou o e-mail só para este IP. */
        BLOQUEOU_IP,
        /** Esta falha bloqueou o e-mail para todos os IPs. */
        BLOQUEOU_CONTA
    }

    /**
     * @throws br.ifpe.gestaorefeitorio.exception.LoginBloqueadoException se o e-mail estiver bloqueado para este IP
     *         ou para todos os IPs (429).
     */
    void verificarBloqueio(String email, String ip);

    ResultadoFalha registrarFalha(String email, String ip);

    /** Esquece as falhas deste IP. O contador da conta continua, porque um ataque de outros IPs pode estar em curso. */
    void registrarSucesso(String email, String ip);

    /** Esquece as falhas e os bloqueios do e-mail em todos os IPs, por exemplo quando o ADMIN redefine a senha. */
    void limpar(String email);
}
