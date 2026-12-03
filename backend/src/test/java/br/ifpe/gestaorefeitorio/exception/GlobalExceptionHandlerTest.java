package br.ifpe.gestaorefeitorio.exception;

import br.ifpe.gestaorefeitorio.model.Nota;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void deveResponder409ComMensagemGenericaEmAlteracaoConcorrente() {
        UUID id = UUID.randomUUID();
        ObjectOptimisticLockingFailureException ex = new ObjectOptimisticLockingFailureException(Nota.class, id);

        ResponseEntity<Map<String, Object>> resposta = handler.handleAlteracaoConcorrente(ex);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        String mensagem = (String) resposta.getBody().get("mensagem");
        assertThat(mensagem).isEqualTo(
                "O registro foi alterado por outra operação ao mesmo tempo. Recarregue e tente novamente.");
        // A mensagem técnica (classe e chave do registro) não chega ao cliente.
        assertThat(mensagem).doesNotContain(id.toString()).doesNotContain("Nota");
    }

    @Test
    void deveResponder400SemDetalhesDoBancoQuandoAIntegridadeEhViolada() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "ERROR: value too long for type character varying(255); SQL [insert into produtos (nome) values (?)]");

        ResponseEntity<Map<String, Object>> resposta = handler.handleIntegridadeDados(ex);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        String mensagem = (String) resposta.getBody().get("mensagem");
        assertThat(mensagem).isEqualTo("Dados inválidos: confira o tamanho e o formato dos campos");
        assertThat(mensagem).doesNotContain("produtos").doesNotContain("varying").doesNotContain("SQL");
    }

    @Test
    void deveResponder400ComMensagemPropriaQuandoOUploadPassaDoLimite() {
        ResponseEntity<Map<String, Object>> resposta =
                handler.handleArquivoInvalido(new MaxUploadSizeExceededException(5 * 1024 * 1024));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resposta.getBody()).containsEntry("mensagem", "Arquivo excede o tamanho máximo permitido");
    }

    @Test
    void deveResponder400ComAMensagemDaValidacaoDoArquivo() {
        ResponseEntity<Map<String, Object>> resposta =
                handler.handleArquivoInvalido(new ArquivoInvalidoException("Arquivo é obrigatório"));

        assertThat(resposta.getBody()).containsEntry("mensagem", "Arquivo é obrigatório");
    }

    // O 403 por perfil também sai sem usuário identificável no contexto (o log mostra "desconhecido").
    @Test
    void deveResponder403PorPerfilMesmoSemUsuarioDaAplicacaoNoContexto() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/usuarios");
        try {
            SecurityContextHolder.clearContext();
            assertThat(handler.handleAcessoNegadoPorPerfil(request).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

            SecurityContextHolder.getContext().setAuthentication(
                    new TestingAuthenticationToken("principal-que-nao-e-usuario", null));
            ResponseEntity<Map<String, Object>> resposta = handler.handleAcessoNegadoPorPerfil(request);
            assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(resposta.getBody()).containsEntry("mensagem", "Acesso negado para o perfil atual");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
