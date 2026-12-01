package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.CardapioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.CardapioResponseDTO;
import br.ifpe.gestaorefeitorio.dto.ItemCardapioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.ItemCardapioResponseDTO;
import br.ifpe.gestaorefeitorio.dto.ProjecaoConsumoDTO;
import br.ifpe.gestaorefeitorio.exception.CardapioJaCadastradoException;
import br.ifpe.gestaorefeitorio.exception.CardapioNaoEncontradoException;
import br.ifpe.gestaorefeitorio.exception.PeriodoInvalidoException;
import br.ifpe.gestaorefeitorio.exception.ProdutoNaoEncontradoException;
import br.ifpe.gestaorefeitorio.exception.ProdutoRepetidoNoCardapioException;
import br.ifpe.gestaorefeitorio.model.Cardapio;
import br.ifpe.gestaorefeitorio.model.ItemCardapio;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.repository.CardapioRepository;
import br.ifpe.gestaorefeitorio.repository.ItemCardapioRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class CardapioServiceImpl implements CardapioService {

    private final CardapioRepository cardapioRepository;
    private final ItemCardapioRepository itemCardapioRepository;
    private final ProdutoRepository produtoRepository;

    @Override
    @Transactional
    public CardapioResponseDTO cadastrar(CardapioRequestDTO request) {
        List<Produto> produtos = validarItens(request);
        String refeicao = request.refeicao().trim();
        if (cardapioRepository.existeNaDataERefeicao(request.data(), refeicao)) {
            log.info("Cadastro de cardápio negado: já existe {} em {}", refeicao, request.data());
            throw new CardapioJaCadastradoException(request.data(), refeicao);
        }

        Cardapio cardapio = gravar(new Cardapio(), refeicao, request);
        List<ItemCardapio> itens = gravarItens(cardapio, produtos, request);

        log.info("Cardápio cadastrado: {} ({}), {} pessoas estimadas, {} item(ns)",
                cardapio.getRefeicao(), cardapio.getData(), cardapio.getPessoasEstimadas(), itens.size());

        return paraDTO(cardapio, itens);
    }

    @Override
    @Transactional
    public CardapioResponseDTO editar(UUID id, CardapioRequestDTO request) {
        List<Produto> produtos = validarItens(request);
        Cardapio cardapio = cardapioRepository.findById(id)
                .orElseThrow(() -> new CardapioNaoEncontradoException(id));
        String refeicao = request.refeicao().trim();
        if (cardapioRepository.existeOutroNaDataERefeicao(request.data(), refeicao, id)) {
            log.info("Edição do cardápio {} negada: já existe {} em {}", id, refeicao, request.data());
            throw new CardapioJaCadastradoException(request.data(), refeicao);
        }

        cardapio = gravar(cardapio, refeicao, request);
        itemCardapioRepository.removerDoCardapio(id);
        List<ItemCardapio> itens = gravarItens(cardapio, produtos, request);

        log.info("Cardápio editado: {} ({} em {}), {} pessoas estimadas, {} item(ns)",
                id, cardapio.getRefeicao(), cardapio.getData(), cardapio.getPessoasEstimadas(), itens.size());

        return paraDTO(cardapio, itens);
    }

    @Override
    @Transactional
    public void excluir(UUID id) {
        Cardapio cardapio = cardapioRepository.findById(id)
                .orElseThrow(() -> new CardapioNaoEncontradoException(id));
        // Pelas entidades, e não pelo DELETE em lote: o Hibernate apaga na ordem pedida (itens antes do cardápio)
        // e os tira do contexto, que não fica com itens apontando para um cardápio já removido.
        itemCardapioRepository.deleteAll(itemCardapioRepository.findByCardapioId(id));
        cardapioRepository.delete(cardapio);

        log.info("Cardápio excluído: {} ({} em {})", id, cardapio.getRefeicao(), cardapio.getData());
    }

    // Valida todos os itens antes de gravar qualquer coisa: com um produto repetido ou inexistente,
    // nenhum cardápio "pela metade" fica persistido.
    private List<Produto> validarItens(CardapioRequestDTO request) {
        long produtosDistintos = request.itens().stream().map(ItemCardapioRequestDTO::produtoId).distinct().count();
        if (produtosDistintos < request.itens().size()) {
            throw new ProdutoRepetidoNoCardapioException();
        }
        return request.itens().stream()
                .map(item -> produtoRepository.findById(item.produtoId())
                        .orElseThrow(() -> new ProdutoNaoEncontradoException(item.produtoId())))
                .toList();
    }

    // saveAndFlush para o índice único acusar aqui, e não no commit, um cadastro simultâneo do mesmo cardápio
    // que passou pela checagem acima ao mesmo tempo.
    private Cardapio gravar(Cardapio cardapio, String refeicao, CardapioRequestDTO request) {
        cardapio.setRefeicao(refeicao);
        cardapio.setData(request.data());
        cardapio.setPessoasEstimadas(request.pessoasEstimadas());
        try {
            return cardapioRepository.saveAndFlush(cardapio);
        } catch (DataIntegrityViolationException e) {
            log.info("Cardápio duplicado barrado pelo banco: {} em {}", refeicao, request.data());
            throw new CardapioJaCadastradoException(request.data(), refeicao);
        }
    }

    private List<ItemCardapio> gravarItens(Cardapio cardapio, List<Produto> produtos, CardapioRequestDTO request) {
        List<ItemCardapio> itens = IntStream.range(0, request.itens().size())
                .mapToObj(i -> {
                    ItemCardapio item = new ItemCardapio();
                    item.setCardapio(cardapio);
                    item.setProduto(produtos.get(i));
                    item.setQuantidadePorPessoa(request.itens().get(i).quantidadePorPessoa());
                    return item;
                })
                .toList();
        return itemCardapioRepository.saveAll(itens);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CardapioResponseDTO> listarTodos() {
        return cardapioRepository.findAll().stream()
                .map(cardapio -> paraDTO(cardapio, itemCardapioRepository.findByCardapioId(cardapio.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CardapioResponseDTO buscarPorId(UUID id) {
        Cardapio cardapio = cardapioRepository.findById(id)
                .orElseThrow(() -> new CardapioNaoEncontradoException(id));
        return paraDTO(cardapio, itemCardapioRepository.findByCardapioId(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjecaoConsumoDTO> projetarConsumoPorPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        if (dataFim.isBefore(dataInicio)) {
            throw new PeriodoInvalidoException();
        }
        return itemCardapioRepository.projetarConsumoPorPeriodo(dataInicio, dataFim).stream()
                .map(projecao -> new ProjecaoConsumoDTO(projecao.produtoId(), projecao.produtoNome(),
                        comEscalaDeQuantidade(projecao.quantidadeEstimada())))
                .toList();
    }

    // Mesma escala da coluna (3 casas) nas duas projeções, para o mesmo valor não voltar como 10 numa resposta
    // e 10.000 na outra (#477). Com os limites do DTO, o maior valor possível é 100 × 10000.
    private static BigDecimal comEscalaDeQuantidade(BigDecimal valor) {
        return valor == null ? null : valor.setScale(3, RoundingMode.HALF_UP);
    }

    private CardapioResponseDTO paraDTO(Cardapio cardapio, List<ItemCardapio> itens) {
        List<ItemCardapioResponseDTO> itensDTO = itens.stream()
                .map(item -> paraItemDTO(item, cardapio.getPessoasEstimadas()))
                .toList();

        return new CardapioResponseDTO(
                cardapio.getId(),
                cardapio.getRefeicao(),
                cardapio.getData(),
                cardapio.getPessoasEstimadas(),
                itensDTO);
    }

    // Projeção de consumo calculada em tempo de leitura, nunca persistida.
    private ItemCardapioResponseDTO paraItemDTO(ItemCardapio item, Integer pessoasEstimadas) {
        BigDecimal projecaoConsumo = comEscalaDeQuantidade(
                item.getQuantidadePorPessoa().multiply(BigDecimal.valueOf(pessoasEstimadas)));

        return new ItemCardapioResponseDTO(
                item.getId(),
                item.getProduto().getId(),
                item.getProduto().getNome(),
                item.getQuantidadePorPessoa(),
                projecaoConsumo);
    }
}
