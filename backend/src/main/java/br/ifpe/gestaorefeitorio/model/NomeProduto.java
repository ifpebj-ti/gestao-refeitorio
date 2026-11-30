package br.ifpe.gestaorefeitorio.model;

import java.util.Locale;

/**
 * Nome de produto sem duplicidade disfarçada (#472): "Açúcar  Mascavo", "acucar mascavo" e " AÇÚCAR MASCAVO "
 * são o mesmo produto. A tabela de acentos é a mesma do translate() da migration V35, para a chave calculada
 * aqui ser sempre igual à que o banco calculou para os produtos já existentes.
 */
public final class NomeProduto {

    static final String COM_ACENTO = "áàâãäéèêëíìîïóòôõöúùûüçñÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇÑ";
    static final String SEM_ACENTO = "aaaaaeeeeiiiiooooouuuucnAAAAAEEEEIIIIOOOOOUUUUCN";

    private NomeProduto() {
    }

    /** Nome para exibir: sem espaços nas pontas e sem espaços repetidos; maiúsculas e acentos ficam. */
    public static String exibicao(String nome) {
        return nome == null ? null : nome.strip().replaceAll("\\s+", " ");
    }

    /** Chave de comparação: o nome de exibição, sem acentos e em minúsculas. */
    public static String chave(String nome) {
        String exibicao = exibicao(nome);
        if (exibicao == null) {
            return null;
        }
        StringBuilder chave = new StringBuilder(exibicao.length());
        for (char c : exibicao.toCharArray()) {
            int posicao = COM_ACENTO.indexOf(c);
            chave.append(posicao >= 0 ? SEM_ACENTO.charAt(posicao) : c);
        }
        return chave.toString().toLowerCase(Locale.ROOT);
    }
}
