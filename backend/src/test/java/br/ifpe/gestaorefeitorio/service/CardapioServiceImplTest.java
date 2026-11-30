package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.CardapioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.CardapioResponseDTO;
import br.ifpe.gestaorefeitorio.dto.ItemCardapioRequestDTO;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Cobre os critérios de aceite da US17/#154 e da US18/#157 (projeção de
 * consumo por período) na camada de regra de negócio, mockando a persistência.
 */
@ExtendWith(MockitoExtension.class)
class CardapioServiceImplTest {

    @Mock
    private CardapioRepository cardapioRepository;

    @Mock
    private ItemCardapioRepository itemCardapioRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @InjectMocks
    private CardapioServiceImpl cardapioService;

    private Produto produtoComId(UUID id, String nome) {
        Produto produto = new Produto();
        produto.setId(id);
        produto.setNome(nome);
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        return produto;
    }

    private void mockearSalvamento() {
        when(cardapioRepository.saveAndFlush(any(Cardapio.class))).thenAnswer(chamada -> {
            Cardapio salvo = chamada.getArgument(0);
            if (salvo.getId() == null) {
                salvo.setId(UUID.randomUUID());
            }
            return salvo;
        });
        when(itemCardapioRepository.saveAll(anyList())).thenAnswer(chamada -> {
            List<ItemCardapio> itens = chamada.getArgument(0);
            itens.forEach(item -> item.setId(UUID.randomUUID()));
            return itens;
        });
    }

    @Test
    void deveCadastrarCardapioCriandoItensComProjecaoDeConsumo() {
        UUID produtoId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId, "Arroz");
        CardapioRequestDTO request = new CardapioRequestDTO(
                "Almoço", LocalDate.now(), 50,
                List.of(new ItemCardapioRequestDTO(produtoId, new BigDecimal("0.200"))));

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produto));
        mockearSalvamento();

        CardapioResponseDTO resposta = cardapioService.cadastrar(request);

        assertThat(resposta.refeicao()).isEqualTo("Almoço");
        assertThat(resposta.pessoasEstimadas()).isEqualTo(50);
        assertThat(resposta.itens()).hasSize(1);
        assertThat(resposta.itens().get(0).produtoId()).isEqualTo(produtoId);
        assertThat(resposta.itens().get(0).quantidadePorPessoa()).isEqualByComparingTo("0.200");
        assertThat(resposta.itens().get(0).projecaoConsumo()).isEqualByComparingTo("10.000");

        verify(cardapioRepository).saveAndFlush(any(Cardapio.class));
        verify(itemCardapioRepository).saveAll(anyList());
    }

    // Unicidade e correção do cardápio (#476).
    private CardapioRequestDTO request(String refeicao, LocalDate data, UUID... produtos) {
        List<ItemCardapioRequestDTO> itens = java.util.Arrays.stream(produtos)
                .map(id -> new ItemCardapioRequestDTO(id, new BigDecimal("0.100")))
                .toList();
        return new CardapioRequestDTO(refeicao, data, 30, itens);
    }

    private Cardapio cardapioComId(UUID id) {
        Cardapio cardapio = new Cardapio();
        cardapio.setId(id);
        cardapio.setRefeicao("Almoço");
        cardapio.setData(LocalDate.of(2026, 3, 2));
        cardapio.setPessoasEstimadas(10);
        return cardapio;
    }

    @Test
    void deveRecusarProdutoRepetidoNosItensSemConsultarNada() {
        UUID produtoId = UUID.randomUUID();

        assertThrows(ProdutoRepetidoNoCardapioException.class,
                () -> cardapioService.cadastrar(request("Almoço", LocalDate.now(), produtoId, produtoId)));

        verifyNoInteractions(cardapioRepository, itemCardapioRepository, produtoRepository);
    }

    @Test
    void deveRecusarCardapioJaCadastradoNaMesmaDataERefeicao() {
        UUID produtoId = UUID.randomUUID();
        LocalDate data = LocalDate.of(2026, 3, 2);
        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produtoComId(produtoId, "Arroz")));
        when(cardapioRepository.existeNaDataERefeicao(data, "Almoço")).thenReturn(true);

        assertThrows(CardapioJaCadastradoException.class,
                () -> cardapioService.cadastrar(request("  Almoço ", data, produtoId)));

        verify(cardapioRepository, never()).saveAndFlush(any());
        verifyNoInteractions(itemCardapioRepository);
    }

    @Test
    void deveTraduzirViolacaoDoIndiceUnicoEmCardapioJaCadastrado() {
        UUID produtoId = UUID.randomUUID();
        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produtoComId(produtoId, "Arroz")));
        when(cardapioRepository.saveAndFlush(any(Cardapio.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("uk_cardapios_data_refeicao"));

        assertThrows(CardapioJaCadastradoException.class,
                () -> cardapioService.cadastrar(request("Jantar", LocalDate.now(), produtoId)));

        verifyNoInteractions(itemCardapioRepository);
    }

    @Test
    void deveEditarSubstituindoOsItens() {
        UUID id = UUID.randomUUID();
        UUID produtoId = UUID.randomUUID();
        LocalDate data = LocalDate.of(2026, 3, 3);
        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produtoComId(produtoId, "Feijão")));
        when(cardapioRepository.findById(id)).thenReturn(Optional.of(cardapioComId(id)));
        when(cardapioRepository.existeOutroNaDataERefeicao(data, "Jantar", id)).thenReturn(false);
        mockearSalvamento();

        CardapioResponseDTO resposta = cardapioService.editar(id, request("Jantar", data, produtoId));

        assertThat(resposta.id()).isEqualTo(id);
        assertThat(resposta.refeicao()).isEqualTo("Jantar");
        assertThat(resposta.data()).isEqualTo(data);
        assertThat(resposta.itens()).singleElement()
                .satisfies(item -> assertThat(item.projecaoConsumo()).isEqualByComparingTo("3.000"));
        verify(itemCardapioRepository).removerDoCardapio(id);
    }

    @Test
    void deveRecusarEdicaoQueColideComOutroCardapio() {
        UUID id = UUID.randomUUID();
        UUID produtoId = UUID.randomUUID();
        LocalDate data = LocalDate.of(2026, 3, 3);
        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produtoComId(produtoId, "Feijão")));
        when(cardapioRepository.findById(id)).thenReturn(Optional.of(cardapioComId(id)));
        when(cardapioRepository.existeOutroNaDataERefeicao(data, "Jantar", id)).thenReturn(true);

        assertThrows(CardapioJaCadastradoException.class,
                () -> cardapioService.editar(id, request("Jantar", data, produtoId)));

        verify(itemCardapioRepository, never()).removerDoCardapio(any());
        verify(cardapioRepository, never()).saveAndFlush(any());
    }

    @Test
    void deveLancarNaoEncontradoAoEditarOuExcluirIdInexistente() {
        UUID id = UUID.randomUUID();
        UUID produtoId = UUID.randomUUID();
        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produtoComId(produtoId, "Feijão")));
        when(cardapioRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(CardapioNaoEncontradoException.class,
                () -> cardapioService.editar(id, request("Jantar", LocalDate.now(), produtoId)));
        assertThrows(CardapioNaoEncontradoException.class, () -> cardapioService.excluir(id));

        verify(itemCardapioRepository, never()).removerDoCardapio(any());
    }

    @Test
    void deveExcluirOsItensEDepoisOCardapio() {
        UUID id = UUID.randomUUID();
        Cardapio cardapio = cardapioComId(id);
        List<ItemCardapio> itens = List.of(new ItemCardapio());
        when(cardapioRepository.findById(id)).thenReturn(Optional.of(cardapio));
        when(itemCardapioRepository.findByCardapioId(id)).thenReturn(itens);

        cardapioService.excluir(id);

        var ordem = inOrder(itemCardapioRepository, cardapioRepository);
        ordem.verify(itemCardapioRepository).deleteAll(itens);
        ordem.verify(cardapioRepository).delete(cardapio);
    }

    @Test
    void deveLancarProdutoNaoEncontradoQuandoItemReferenciaProdutoInexistente() {
        UUID produtoId = UUID.randomUUID();
        CardapioRequestDTO request = new CardapioRequestDTO(
                "Jantar", LocalDate.now(), 20,
                List.of(new ItemCardapioRequestDTO(produtoId, new BigDecimal("0.150"))));

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.empty());

        assertThrows(ProdutoNaoEncontradoException.class, () -> cardapioService.cadastrar(request));

        verifyNoInteractions(cardapioRepository, itemCardapioRepository);
    }

    @Test
    void deveLancarCardapioNaoEncontradoAoBuscarPorIdInexistente() {
        UUID id = UUID.randomUUID();
        when(cardapioRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(CardapioNaoEncontradoException.class, () -> cardapioService.buscarPorId(id));

        verifyNoInteractions(itemCardapioRepository);
    }

    @Test
    void deveConsolidarProjecaoPorProdutoDentroDoPeriodo() {
        LocalDate dataInicio = LocalDate.of(2026, 1, 1);
        LocalDate dataFim = LocalDate.of(2026, 1, 31);
        ProjecaoConsumoDTO projecaoArroz = new ProjecaoConsumoDTO(UUID.randomUUID(), "Arroz", new BigDecimal("30.000"));
        when(itemCardapioRepository.projetarConsumoPorPeriodo(dataInicio, dataFim))
                .thenReturn(List.of(projecaoArroz));

        List<ProjecaoConsumoDTO> resposta = cardapioService.projetarConsumoPorPeriodo(dataInicio, dataFim);

        assertThat(resposta).containsExactly(projecaoArroz);
    }

    @Test
    void deveLancarPeriodoInvalidoQuandoDataFimAnteriorADataInicio() {
        LocalDate dataInicio = LocalDate.of(2026, 1, 31);
        LocalDate dataFim = LocalDate.of(2026, 1, 1);

        assertThrows(PeriodoInvalidoException.class,
                () -> cardapioService.projetarConsumoPorPeriodo(dataInicio, dataFim));

        verifyNoInteractions(itemCardapioRepository);
    }

    @Test
    void deveRetornarListaVaziaQuandoSemCardapioNoPeriodo() {
        LocalDate dataInicio = LocalDate.of(2026, 1, 1);
        LocalDate dataFim = LocalDate.of(2026, 1, 31);
        when(itemCardapioRepository.projetarConsumoPorPeriodo(dataInicio, dataFim)).thenReturn(List.of());

        List<ProjecaoConsumoDTO> resposta = cardapioService.projetarConsumoPorPeriodo(dataInicio, dataFim);

        assertThat(resposta).isEmpty();
    }
}
