package br.ifpe.gestaorefeitorio.util;

/**
 * Mascara dados pessoais antes de irem para o log (#509). Os logs vão para o Loki e ficam fora do controle do
 * banco, então um e-mail completo neles seria PII guardada sem necessidade (LGPD).
 */
public final class LogSeguro {

    private static final String OCULTO = "***";

    private LogSeguro() {
    }

    /**
     * {@code maria.silva@ifpe.edu.br} vira {@code m***@ifpe.edu.br}: o domínio continua útil para investigar
     * (institucional ou não), e a primeira letra ajuda a cruzar com a trilha de auditoria, que guarda o ID.
     * Valor sem {@code @} pode ser o que a pessoa digitou no lugar do e-mail, então é ocultado por inteiro.
     */
    public static String email(String email) {
        if (email == null) {
            return OCULTO;
        }
        String valor = email.strip();
        int arroba = valor.lastIndexOf('@');
        if (arroba <= 0 || arroba == valor.length() - 1) {
            return OCULTO;
        }
        return valor.charAt(0) + OCULTO + valor.substring(arroba);
    }
}
