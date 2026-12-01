package br.ifpe.gestaorefeitorio.controller;

import br.ifpe.gestaorefeitorio.exception.PaginacaoInvalidaException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;
import java.util.Optional;

/**
 * Leitura dos parâmetros {@code page}, {@code size} e {@code sort} das listagens (#487).
 * A paginação é opcional: sem {@code page} nem {@code size}, a listagem continua devolvendo a lista inteira,
 * porque telas como consumo e alertas precisam de todos os produtos e movimentações.
 */
final class Paginacao {

    static final int TAMANHO_PADRAO = 20;
    static final int TAMANHO_MAXIMO = 100;

    private Paginacao() {
    }

    /**
     * @param camposPermitidos nome do campo na API para a propriedade da entidade; ordenar por um campo fora
     *                         dessa lista responde 400, em vez de expor (ou quebrar com) um campo interno.
     * @param ordemPadrao      usada quando {@code sort} não vem.
     */
    static Optional<Pageable> ler(Integer page, Integer size, String sort,
                                  Map<String, String> camposPermitidos, Sort ordemPadrao) {
        if (page == null && size == null) {
            return Optional.empty();
        }
        int pagina = page == null ? 0 : page;
        int tamanho = size == null ? TAMANHO_PADRAO : size;
        if (pagina < 0) {
            throw new PaginacaoInvalidaException("page não pode ser negativo");
        }
        if (tamanho < 1) {
            throw new PaginacaoInvalidaException("size precisa ser maior que zero");
        }
        // Acima do máximo não é erro: a resposta só vem com o tamanho máximo, e o "size" do envelope mostra isso.
        tamanho = Math.min(tamanho, TAMANHO_MAXIMO);
        // O id desempata registros com o mesmo valor (dois produtos com o mesmo nome): sem ele, o banco pode
        // trazer o mesmo registro em duas páginas, ou pular um.
        Sort ordem = ordem(sort, camposPermitidos, ordemPadrao).and(Sort.by(Sort.Direction.ASC, "id"));
        return Optional.of(PageRequest.of(pagina, tamanho, ordem));
    }

    private static Sort ordem(String sort, Map<String, String> camposPermitidos, Sort ordemPadrao) {
        if (sort == null || sort.isBlank()) {
            return ordemPadrao;
        }
        String[] partes = sort.split(",", -1);
        String campo = partes[0].trim();
        String propriedade = camposPermitidos.get(campo);
        if (propriedade == null) {
            throw new PaginacaoInvalidaException(
                    "sort só aceita: " + String.join(", ", camposPermitidos.keySet().stream().sorted().toList()));
        }
        if (partes.length > 2) {
            throw new PaginacaoInvalidaException("sort deve ter o formato campo,asc ou campo,desc");
        }
        String direcao = partes.length == 2 ? partes[1].trim().toLowerCase() : "asc";
        return switch (direcao) {
            case "asc" -> Sort.by(Sort.Direction.ASC, propriedade);
            case "desc" -> Sort.by(Sort.Direction.DESC, propriedade);
            default -> throw new PaginacaoInvalidaException("a direção do sort deve ser asc ou desc");
        };
    }
}
