package br.ifpe.gestaorefeitorio.repository;

import br.ifpe.gestaorefeitorio.model.LocalArmazenamento;
import br.ifpe.gestaorefeitorio.model.Movimentacao;
import br.ifpe.gestaorefeitorio.model.Produto;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.OrigemMovimentacao;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import br.ifpe.gestaorefeitorio.model.enums.TipoMovimentacao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@Testcontainers
class MovimentacaoSpecificationsTest {

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MovimentacaoRepository movimentacaoRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private LocalArmazenamentoRepository localArmazenamentoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private void registrarEntrada(Produto produto, LocalArmazenamento local, Usuario responsavel) {
        Movimentacao movimentacao = new Movimentacao();
        movimentacao.setProduto(produto);
        movimentacao.setLocal(local);
        movimentacao.setTipo(TipoMovimentacao.ENTRADA);
        movimentacao.setOrigem(OrigemMovimentacao.EXTERNA);
        movimentacao.setQuantidade(BigDecimal.TEN);
        movimentacao.setValor(new BigDecimal("10.00"));
        movimentacao.setData(LocalDate.now());
        movimentacao.setResponsavel(responsavel);
        movimentacaoRepository.save(movimentacao);
    }

    // Paginada, a busca também faz a consulta de contagem, onde o fetch de produto e local é inválido no Hibernate.
    @Test
    void entradasDisponiveisDevemFuncionarEmConsultaPaginadaComContagem() {
        Produto produto = new Produto();
        produto.setNome("Arroz " + UUID.randomUUID());
        produto.setCategoria("Secos");
        produto.setUnidadeMedida("kg");
        produto = produtoRepository.save(produto);
        LocalArmazenamento local = new LocalArmazenamento();
        local.setNome("Local " + UUID.randomUUID());
        local = localArmazenamentoRepository.save(local);
        Usuario responsavel = new Usuario();
        responsavel.setNome("Nutricionista");
        responsavel.setEmail("nutri-" + UUID.randomUUID() + "@ifpe.edu.br");
        responsavel.setPerfil(Perfil.NUTRICIONISTA);
        responsavel.setAtivo(true);
        responsavel = usuarioRepository.save(responsavel);
        for (int i = 0; i < 3; i++) {
            registrarEntrada(produto, local, responsavel);
        }

        Page<Movimentacao> pagina = movimentacaoRepository.findAll(
                MovimentacaoSpecifications.entradasDisponiveis(null, null, produto.getId(), null),
                PageRequest.of(0, 2));

        String nomeProduto = produto.getNome();
        assertThat(pagina.getTotalElements()).isEqualTo(3);
        assertThat(pagina.getContent()).hasSize(2)
                .allSatisfy(entrada -> assertThat(entrada.getProduto().getNome()).isEqualTo(nomeProduto));
    }
}
