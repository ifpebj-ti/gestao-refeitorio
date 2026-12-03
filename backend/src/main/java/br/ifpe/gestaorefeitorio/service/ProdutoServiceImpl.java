package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.PaginaDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import br.ifpe.gestaorefeitorio.dto.MovimentacaoHistoricoDTO;
import br.ifpe.gestaorefeitorio.dto.ProdutoControleValidadeDTO;
import br.ifpe.gestaorefeitorio.dto.ProdutoQuantidadeMinimaDTO;
import br.ifpe.gestaorefeitorio.dto.ProdutoRequestDTO;
import br.ifpe.gestaorefeitorio.dto.ProdutoResponseDTO;
import br.ifpe.gestaorefeitorio.dto.ProdutoUnidadeMedidaDTO;
import br.ifpe.gestaorefeitorio.dto.ProdutoValorReferenciaDTO;
import br.ifpe.gestaorefeitorio.dto.SaldoPorLocalDTO;
import br.ifpe.gestaorefeitorio.dto.SaldoProdutoDTO;
import br.ifpe.gestaorefeitorio.exception.ProdutoComMovimentacoesException;
import br.ifpe.gestaorefeitorio.exception.ProdutoNaoEncontradoException;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.exception.ProdutoJaCadastradoException;
import br.ifpe.gestaorefeitorio.model.NomeProduto;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.ProducaoInterna;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.repository.ItemCardapioRepository;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoRepository;
import br.ifpe.gestaorefeitorio.repository.ProducaoInternaRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import br.ifpe.gestaorefeitorio.util.LogSeguro;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProdutoServiceImpl implements ProdutoService {

    private final ProdutoRepository produtoRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final ProducaoInternaRepository producaoInternaRepository;
    private final ItemCardapioRepository itemCardapioRepository;

    @Override
    public ProdutoResponseDTO cadastrar(ProdutoRequestDTO request) {
        // Mesmo insumo cadastrado duas vezes divide o saldo e os relatórios (#472).
        String nome = NomeProduto.exibicao(request.nome());
        produtoRepository.findByNomeNormalizado(NomeProduto.chave(nome)).ifPresent(existente -> {
            log.info("Cadastro de produto negado: '{}' já existe como '{}'", nome, existente.getNome());
            throw new ProdutoJaCadastradoException(existente.getNome());
        });

        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setCategoria(request.categoria());
        produto.setUnidadeMedida(request.unidadeMedida());
        produto.setValorReferencia(request.valorReferencia());
        try {
            produto = produtoRepository.save(produto);
        } catch (DataIntegrityViolationException e) {
            // Dois cadastros iguais ao mesmo tempo: os dois passam pela checagem acima, e o índice barra o segundo.
            log.info("Cadastro de produto negado pelo índice único: '{}'", nome);
            throw new ProdutoJaCadastradoException(nome);
        }

        log.info("Produto cadastrado: {} ({})", produto.getNome(), produto.getCategoria());
        return paraDTO(produto);
    }

    @Override
    public List<ProdutoResponseDTO> listarTodos() {
        return paraDTOs(produtoRepository.findAllByOrderByNomeAsc());
    }

    @Override
    public List<ProdutoResponseDTO> listarPorCategoria(String categoria) {
        return paraDTOs(produtoRepository.findByCategoriaIgnoreCaseOrderByNomeAsc(categoria));
    }

    @Override
    public PaginaDTO<ProdutoResponseDTO> listar(String categoria, Pageable paginacao) {
        Page<Produto> pagina = categoria == null || categoria.isBlank()
                ? produtoRepository.findAll(paginacao)
                : produtoRepository.findByCategoriaIgnoreCase(categoria, paginacao);
        List<ProdutoResponseDTO> conteudo = paraDTOs(pagina.getContent());
        return PaginaDTO.de(new PageImpl<>(conteudo, pagina.getPageable(), pagina.getTotalElements()));
    }

    @Override
    public ProdutoResponseDTO buscarPorId(UUID id) {
        return paraDTO(buscarEntidade(id));
    }

    @Override
    public ProdutoResponseDTO atualizarUnidadeMedida(UUID id, ProdutoUnidadeMedidaDTO request, Usuario responsavel) {
        Produto produto = buscarEntidade(id);
        String unidadeAnterior = produto.getUnidadeMedida();
        produto.setUnidadeMedida(request.unidadeMedida());
        produto = produtoRepository.save(produto);

        log.info("Unidade de medida alterada: produto {} ({}), {} -> {}, por {}",
                produto.getId(), produto.getNome(), unidadeAnterior, produto.getUnidadeMedida(),
                LogSeguro.email(responsavel.getEmail()));

        return paraDTO(produto);
    }

    @Override
    public ProdutoResponseDTO atualizarQuantidadeMinima(UUID id, ProdutoQuantidadeMinimaDTO request, Usuario responsavel) {
        Produto produto = buscarEntidade(id);
        BigDecimal quantidadeAnterior = produto.getQuantidadeMinima();
        produto.setQuantidadeMinima(request.quantidadeMinima());
        produto = produtoRepository.save(produto);

        log.info("Quantidade mínima alterada: produto {} ({}), {} -> {}, por {}",
                produto.getId(), produto.getNome(), quantidadeAnterior, produto.getQuantidadeMinima(),
                LogSeguro.email(responsavel.getEmail()));

        return paraDTO(produto);
    }

    @Override
    public ProdutoResponseDTO atualizarValorReferencia(UUID id, ProdutoValorReferenciaDTO request, Usuario responsavel) {
        Produto produto = buscarEntidade(id);
        BigDecimal valorAnterior = produto.getValorReferencia();
        produto.setValorReferencia(request.valorReferencia());
        produto = produtoRepository.save(produto);

        log.info("Valor de referência alterado: produto {} ({}), {} -> {}, por {}",
                produto.getId(), produto.getNome(), valorAnterior, produto.getValorReferencia(),
                LogSeguro.email(responsavel.getEmail()));

        return paraDTO(produto);
    }

    @Override
    public ProdutoResponseDTO atualizarControleValidade(UUID id, ProdutoControleValidadeDTO request, Usuario responsavel) {
        Produto produto = buscarEntidade(id);
        Boolean controlaValidadeAnterior = produto.getControlaValidade();
        produto.setControlaValidade(request.controlaValidade());
        produto = produtoRepository.save(produto);

        log.info("Controle de validade alterado: produto {} ({}), {} -> {}, por {}",
                produto.getId(), produto.getNome(), controlaValidadeAnterior, produto.getControlaValidade(),
                LogSeguro.email(responsavel.getEmail()));

        return paraDTO(produto);
    }

    @Override
    public List<SaldoPorLocalDTO> listarSaldoPorLocal(UUID produtoId) {
        buscarEntidade(produtoId); // valida que o produto existe (404 se não)
        return movimentacaoRepository.listarSaldoPorLocal(produtoId);
    }

    @Override
    public List<MovimentacaoHistoricoDTO> listarHistorico(UUID produtoId) {
        buscarEntidade(produtoId); // valida que o produto existe (404 se não)
        List<Movimentacao> movimentacoes = movimentacaoRepository.findByProdutoIdOrderByDataDesc(produtoId);

        // Só movimentações de produção interna (US13) têm registro em ProducaoInterna —
        // busca em lote pra não gerar uma query por linha do histórico.
        Map<UUID, ProducaoInterna> producoesPorMovimentacao = producaoInternaRepository
                .findByMovimentacaoIdIn(movimentacoes.stream().map(Movimentacao::getId).toList())
                .stream()
                .collect(Collectors.toMap(pi -> pi.getMovimentacao().getId(), Function.identity()));

        return movimentacoes.stream()
                .map(movimentacao -> paraHistoricoDTO(movimentacao, producoesPorMovimentacao.get(movimentacao.getId())))
                .toList();
    }

    @Override
    @Transactional
    public void excluir(UUID id) {
        Produto produto = buscarEntidade(id);

        if (movimentacaoRepository.existsByProdutoId(id) || itemCardapioRepository.existsByProdutoId(id)) {
            throw new ProdutoComMovimentacoesException();
        }

        produtoRepository.delete(produto);
        log.info("Produto excluído: {} ({})", produto.getNome(), produto.getId());
    }

    private Produto buscarEntidade(UUID id) {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new ProdutoNaoEncontradoException(id));
    }

    private ProdutoResponseDTO paraDTO(Produto produto) {
        BigDecimal saldoTotal = movimentacaoRepository.calcularSaldoTotal(produto.getId());
        boolean temMovimentacoes = movimentacaoRepository.existsByProdutoId(produto.getId());
        boolean temCardapio = itemCardapioRepository.existsByProdutoId(produto.getId());
        return montarDTO(produto, saldoTotal, temMovimentacoes, temCardapio);
    }

    // Listagem com 2 consultas em lote em vez de 3 por produto (#573): com 60 usuários, as consultas por produto
    // esgotavam o pool de conexões. Produto ausente do resultado de saldos não tem nenhuma movimentação.
    private List<ProdutoResponseDTO> paraDTOs(List<Produto> produtos) {
        if (produtos.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = produtos.stream().map(Produto::getId).toList();
        Map<UUID, BigDecimal> saldos = movimentacaoRepository.calcularSaldosTotais(ids).stream()
                .collect(Collectors.toMap(SaldoProdutoDTO::produtoId, SaldoProdutoDTO::saldo));
        Set<UUID> emCardapio = itemCardapioRepository.buscarProdutosEmCardapio(ids);

        return produtos.stream()
                .map(produto -> montarDTO(produto,
                        saldos.getOrDefault(produto.getId(), BigDecimal.ZERO),
                        saldos.containsKey(produto.getId()),
                        emCardapio.contains(produto.getId())))
                .toList();
    }

    private ProdutoResponseDTO montarDTO(Produto produto, BigDecimal saldoTotal,
                                         boolean temMovimentacoes, boolean temCardapio) {
        boolean temSaldo = saldoTotal != null && saldoTotal.compareTo(BigDecimal.ZERO) > 0;
        boolean podeExcluir = !temMovimentacoes && !temCardapio && !temSaldo;

        return new ProdutoResponseDTO(
                produto.getId(),
                produto.getNome(),
                produto.getCategoria(),
                produto.getUnidadeMedida(),
                produto.getValorReferencia(),
                produto.getQuantidadeMinima(),
                produto.getControlaValidade(),
                saldoTotal,
                podeExcluir);
    }

    private MovimentacaoHistoricoDTO paraHistoricoDTO(Movimentacao movimentacao, ProducaoInterna producaoInterna) {
        return new MovimentacaoHistoricoDTO(
                movimentacao.getId(),
                movimentacao.getTipo(),
                movimentacao.getQuantidade(),
                movimentacao.getData(),
                movimentacao.getLocal().getId(),
                movimentacao.getLocal().getNome(),
                movimentacao.getOrigem(),
                movimentacao.getTipoSaida(),
                movimentacao.getValor(),
                movimentacao.getDataValidade(),
                movimentacao.getResponsavel().getNome(),
                movimentacao.getResponsavel().getEmail(),
                producaoInterna != null ? producaoInterna.getSetor().getNome() : null,
                producaoInterna != null ? producaoInterna.getResponsavelSetor() : null,
                movimentacao.getLote());
    }
}
