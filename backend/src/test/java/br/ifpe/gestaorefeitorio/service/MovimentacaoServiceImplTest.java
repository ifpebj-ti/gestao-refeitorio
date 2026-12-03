package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.MovimentacaoRequestDTO;
import br.ifpe.gestaorefeitorio.dto.MovimentacaoResponseDTO;
import br.ifpe.gestaorefeitorio.dto.MovimentacaoSaidaRequestDTO;
import br.ifpe.gestaorefeitorio.exception.DataValidadeInvalidaException;
import br.ifpe.gestaorefeitorio.exception.LocalArmazenamentoNaoEncontradoException;
import br.ifpe.gestaorefeitorio.exception.ProdutoNaoEncontradoException;
import br.ifpe.gestaorefeitorio.exception.SaldoInsuficienteException;
import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.OrigemMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.TipoMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.TipoSaida;
import br.ifpe.gestaorefeitorio.repository.LocalArmazenamentoRepository;
import br.ifpe.gestaorefeitorio.repository.MovimentacaoRepository;
import br.ifpe.gestaorefeitorio.repository.ProdutoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Cobre os critérios de aceite da US07/#84 na camada de regra de negócio,
 * mockando a persistência.
 */
@ExtendWith(MockitoExtension.class)
class MovimentacaoServiceImplTest {

    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private LocalArmazenamentoRepository localArmazenamentoRepository;

    @InjectMocks
    private MovimentacaoServiceImpl movimentacaoService;

    private Produto produtoComId(UUID id) {
        Produto produto = new Produto();
        produto.setId(id);
        produto.setNome("Arroz");
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        return produto;
    }

    private LocalArmazenamento localComId(UUID id) {
        LocalArmazenamento local = new LocalArmazenamento();
        local.setId(id);
        local.setNome("Despensa");
        return local;
    }

    private Usuario responsavel() {
        Usuario usuario = new Usuario();
        usuario.setNome("Cozinha");
        usuario.setEmail("cozinha@ifpe.edu.br");
        usuario.setPerfil(Perfil.COZINHA);
        usuario.setAtivo(true);
        return usuario;
    }

    private Movimentacao registrarEntradaComLote(String lote) {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        MovimentacaoRequestDTO request = new MovimentacaoRequestDTO(
                produtoId, localId, new BigDecimal("10"), LocalDate.now(),
                OrigemMovimentacao.EXTERNA, new BigDecimal("50.00"), null, null, lote);

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produtoComId(produtoId)));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(localComId(localId)));
        when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(chamada -> chamada.getArgument(0));
        when(movimentacaoRepository.calcularSaldo(produtoId, localId)).thenReturn(new BigDecimal("10"));

        MovimentacaoResponseDTO resposta = movimentacaoService.registrarEntrada(request, responsavel());

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertThat(resposta.lote()).isEqualTo(captor.getValue().getLote());
        return captor.getValue();
    }

    @Test
    void deveGravarLoteSemEspacosNasPontasAoRegistrarEntrada() {
        assertThat(registrarEntradaComLote("  L-2026-01  ").getLote()).isEqualTo("L-2026-01");
    }

    @Test
    void deveGravarLoteNuloQuandoInformadoEmBranco() {
        assertThat(registrarEntradaComLote("   ").getLote()).isNull();
    }

    @Test
    void deveRegistrarEntradaEAumentarSaldo() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        LocalArmazenamento local = localComId(localId);
        MovimentacaoRequestDTO request = new MovimentacaoRequestDTO(
                produtoId, localId, new BigDecimal("10"), LocalDate.now(),
                OrigemMovimentacao.EXTERNA, new BigDecimal("50.00"), null);

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(local));
        when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(chamada -> {
            Movimentacao salva = chamada.getArgument(0);
            salva.setId(UUID.randomUUID());
            return salva;
        });
        when(movimentacaoRepository.calcularSaldo(produtoId, localId)).thenReturn(new BigDecimal("10"));

        MovimentacaoResponseDTO resposta = movimentacaoService.registrarEntrada(request, responsavel());

        assertThat(resposta.tipo()).isEqualTo(TipoMovimentacao.ENTRADA);
        assertThat(resposta.produtoId()).isEqualTo(produtoId);
        assertThat(resposta.localId()).isEqualTo(localId);
        assertThat(resposta.quantidade()).isEqualByComparingTo("10");
        assertThat(resposta.saldoAtual()).isEqualByComparingTo("10");

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertThat(captor.getValue().getTipo()).isEqualTo(TipoMovimentacao.ENTRADA);
    }

    @Test
    void deveLancarProdutoNaoEncontradoQuandoProdutoInexistente() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        MovimentacaoRequestDTO request = new MovimentacaoRequestDTO(
                produtoId, localId, new BigDecimal("10"), LocalDate.now(),
                OrigemMovimentacao.EXTERNA, new BigDecimal("50.00"), null);

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.empty());

        assertThrows(ProdutoNaoEncontradoException.class,
                () -> movimentacaoService.registrarEntrada(request, responsavel()));

        verifyNoInteractions(localArmazenamentoRepository, movimentacaoRepository);
    }

    @Test
    void deveLancarLocalNaoEncontradoQuandoLocalInexistente() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        MovimentacaoRequestDTO request = new MovimentacaoRequestDTO(
                produtoId, localId, new BigDecimal("10"), LocalDate.now(),
                OrigemMovimentacao.EXTERNA, new BigDecimal("50.00"), null);

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.empty());

        assertThrows(LocalArmazenamentoNaoEncontradoException.class,
                () -> movimentacaoService.registrarEntrada(request, responsavel()));

        verifyNoInteractions(movimentacaoRepository);
    }

    @Test
    void deveRegistrarSaidaEReduzirSaldo() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        LocalArmazenamento local = localComId(localId);
        MovimentacaoSaidaRequestDTO request = new MovimentacaoSaidaRequestDTO(
                produtoId, localId, new BigDecimal("4"), LocalDate.now(), TipoSaida.CONSUMO);

        when(produtoRepository.buscarParaAtualizar(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(local));
        when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(chamada -> {
            Movimentacao salva = chamada.getArgument(0);
            salva.setId(UUID.randomUUID());
            return salva;
        });
        when(movimentacaoRepository.calcularSaldo(produtoId, localId)).thenReturn(new BigDecimal("6"));

        MovimentacaoResponseDTO resposta = movimentacaoService.registrarSaida(request, responsavel());

        assertThat(resposta.tipo()).isEqualTo(TipoMovimentacao.SAIDA);
        assertThat(resposta.tipoSaida()).isEqualTo(TipoSaida.CONSUMO);
        assertThat(resposta.quantidade()).isEqualByComparingTo("4");
        assertThat(resposta.saldoAtual()).isEqualByComparingTo("6");

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertThat(captor.getValue().getTipo()).isEqualTo(TipoMovimentacao.SAIDA);
        assertThat(captor.getValue().getTipoSaida()).isEqualTo(TipoSaida.CONSUMO);
    }

    @Test
    void deveLancarProdutoNaoEncontradoAoRegistrarSaidaEmProdutoInexistente() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        MovimentacaoSaidaRequestDTO request = new MovimentacaoSaidaRequestDTO(
                produtoId, localId, new BigDecimal("4"), LocalDate.now(), TipoSaida.CONSUMO);

        when(produtoRepository.buscarParaAtualizar(produtoId)).thenReturn(Optional.empty());

        assertThrows(ProdutoNaoEncontradoException.class,
                () -> movimentacaoService.registrarSaida(request, responsavel()));

        verifyNoInteractions(localArmazenamentoRepository, movimentacaoRepository);
    }

    @Test
    void deveLancarLocalNaoEncontradoAoRegistrarSaidaEmLocalInexistente() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        MovimentacaoSaidaRequestDTO request = new MovimentacaoSaidaRequestDTO(
                produtoId, localId, new BigDecimal("4"), LocalDate.now(), TipoSaida.PERDA);

        when(produtoRepository.buscarParaAtualizar(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.empty());

        assertThrows(LocalArmazenamentoNaoEncontradoException.class,
                () -> movimentacaoService.registrarSaida(request, responsavel()));

        verifyNoInteractions(movimentacaoRepository);
    }

    @Test
    void deveLancarSaldoInsuficienteQuandoSaidaMaiorQueSaldoDisponivel() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        LocalArmazenamento local = localComId(localId);
        MovimentacaoSaidaRequestDTO request = new MovimentacaoSaidaRequestDTO(
                produtoId, localId, new BigDecimal("5"), LocalDate.now(), TipoSaida.CONSUMO);

        when(produtoRepository.buscarParaAtualizar(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(local));
        when(movimentacaoRepository.calcularSaldo(produtoId, localId)).thenReturn(new BigDecimal("2"));

        assertThrows(SaldoInsuficienteException.class,
                () -> movimentacaoService.registrarSaida(request, responsavel()));

        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void devePermitirSaidaQuandoQuantidadeIgualAoSaldoDisponivel() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        LocalArmazenamento local = localComId(localId);
        MovimentacaoSaidaRequestDTO request = new MovimentacaoSaidaRequestDTO(
                produtoId, localId, new BigDecimal("2"), LocalDate.now(), TipoSaida.CONSUMO);

        when(produtoRepository.buscarParaAtualizar(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(local));
        when(movimentacaoRepository.calcularSaldo(produtoId, localId)).thenReturn(new BigDecimal("2"));
        when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(chamada -> {
            Movimentacao salva = chamada.getArgument(0);
            salva.setId(UUID.randomUUID());
            return salva;
        });

        MovimentacaoResponseDTO resposta = movimentacaoService.registrarSaida(request, responsavel());

        assertThat(resposta.tipo()).isEqualTo(TipoMovimentacao.SAIDA);
        verify(movimentacaoRepository).save(any(Movimentacao.class));
    }

    @Test
    void deveRegistrarEntradaPersistindoDataValidadeQuandoInformada() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        LocalArmazenamento local = localComId(localId);
        LocalDate dataValidade = LocalDate.now().plusDays(30);
        MovimentacaoRequestDTO request = new MovimentacaoRequestDTO(
                produtoId, localId, new BigDecimal("10"), LocalDate.now(),
                OrigemMovimentacao.EXTERNA, new BigDecimal("50.00"), dataValidade);

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(local));
        when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(chamada -> {
            Movimentacao salva = chamada.getArgument(0);
            salva.setId(UUID.randomUUID());
            return salva;
        });
        when(movimentacaoRepository.calcularSaldo(produtoId, localId)).thenReturn(new BigDecimal("10"));

        MovimentacaoResponseDTO resposta = movimentacaoService.registrarEntrada(request, responsavel());

        assertThat(resposta.dataValidade()).isEqualTo(dataValidade);
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertThat(captor.getValue().getDataValidade()).isEqualTo(dataValidade);
    }

    @Test
    void deveRegistrarEntradaSemDataValidadeQuandoNaoInformada() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        LocalArmazenamento local = localComId(localId);
        MovimentacaoRequestDTO request = new MovimentacaoRequestDTO(
                produtoId, localId, new BigDecimal("10"), LocalDate.now(),
                OrigemMovimentacao.EXTERNA, new BigDecimal("50.00"), null);

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(local));
        when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(chamada -> {
            Movimentacao salva = chamada.getArgument(0);
            salva.setId(UUID.randomUUID());
            return salva;
        });
        when(movimentacaoRepository.calcularSaldo(produtoId, localId)).thenReturn(new BigDecimal("10"));

        MovimentacaoResponseDTO resposta = movimentacaoService.registrarEntrada(request, responsavel());

        assertThat(resposta.dataValidade()).isNull();
    }

    @Test
    void deveLancarDataValidadeInvalidaQuandoAnteriorADataDaMovimentacao() {
        UUID produtoId = UUID.randomUUID();
        UUID localId = UUID.randomUUID();
        Produto produto = produtoComId(produtoId);
        LocalArmazenamento local = localComId(localId);
        LocalDate data = LocalDate.now();
        MovimentacaoRequestDTO request = new MovimentacaoRequestDTO(
                produtoId, localId, new BigDecimal("10"), data,
                OrigemMovimentacao.EXTERNA, new BigDecimal("50.00"), data.minusDays(1));

        when(produtoRepository.findById(produtoId)).thenReturn(Optional.of(produto));
        when(localArmazenamentoRepository.findById(localId)).thenReturn(Optional.of(local));

        assertThrows(DataValidadeInvalidaException.class,
                () -> movimentacaoService.registrarEntrada(request, responsavel()));

        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void deveListarHistoricoComSaldoPorProdutoELocalEResponsavel() {
        Produto produto = new Produto();
        produto.setId(UUID.randomUUID());
        produto.setNome("Arroz");
        LocalArmazenamento local = new LocalArmazenamento();
        local.setId(UUID.randomUUID());
        local.setNome("Despensa");
        Usuario responsavel = new Usuario();
        responsavel.setNome("Nutri");
        responsavel.setEmail("nutri@ifpe.edu.br");
        responsavel.setPerfil(Perfil.NUTRICIONISTA);

        Movimentacao entrada = new Movimentacao();
        entrada.setId(UUID.randomUUID());
        entrada.setProduto(produto);
        entrada.setLocal(local);
        entrada.setTipo(TipoMovimentacao.ENTRADA);
        entrada.setOrigem(OrigemMovimentacao.EXTERNA);
        entrada.setQuantidade(new BigDecimal("10"));
        entrada.setData(LocalDate.of(2026, 11, 10));
        entrada.setLote("L-01");
        entrada.setResponsavel(responsavel);

        Usuario cozinha = new Usuario();
        cozinha.setNome("Equipe Cozinha");
        cozinha.setEmail("cozinha@ifpe.edu.br");
        cozinha.setPerfil(Perfil.COZINHA);

        Movimentacao saida = new Movimentacao();
        saida.setId(UUID.randomUUID());
        saida.setProduto(produto);
        saida.setLocal(local);
        saida.setTipo(TipoMovimentacao.SAIDA);
        saida.setTipoSaida(TipoSaida.CONSUMO);
        saida.setQuantidade(new BigDecimal("3"));
        saida.setResponsavel(cozinha);

        when(movimentacaoRepository.findAll()).thenReturn(java.util.List.of(entrada, saida));
        when(movimentacaoRepository.calcularSaldo(produto.getId(), local.getId())).thenReturn(new BigDecimal("7"));

        java.util.List<MovimentacaoResponseDTO> historico = movimentacaoService.listarHistorico();

        assertThat(historico).hasSize(2);
        MovimentacaoResponseDTO primeira = historico.get(0);
        assertThat(primeira.produtoNome()).isEqualTo("Arroz");
        assertThat(primeira.localNome()).isEqualTo("Despensa");
        assertThat(primeira.tipo()).isEqualTo(TipoMovimentacao.ENTRADA);
        assertThat(primeira.saldoAtual()).isEqualByComparingTo("7");
        assertThat(primeira.responsavelEmail()).isEqualTo("nutri@ifpe.edu.br");
        assertThat(primeira.responsavelPerfil()).isEqualTo("NUTRICIONISTA");
        assertThat(primeira.lote()).isEqualTo("L-01");

        MovimentacaoResponseDTO segunda = historico.get(1);
        assertThat(segunda.tipoSaida()).isEqualTo(TipoSaida.CONSUMO);
        assertThat(segunda.responsavelNome()).isEqualTo("Equipe Cozinha");
        assertThat(segunda.responsavelEmail()).isEqualTo("cozinha@ifpe.edu.br");
        assertThat(segunda.responsavelPerfil()).isEqualTo("COZINHA");
    }
}
