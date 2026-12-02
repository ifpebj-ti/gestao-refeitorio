package br.ifpe.gestaorefeitorio.exception;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.util.LogSeguro;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // JSON malformado ou valor fora do enum (ex.: "perfil":"GERENTE"): erro de quem chamou, não do servidor.
    // A mensagem do Jackson cita classes internas, então o cliente recebe só um texto genérico.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleCorpoIlegivel(HttpMessageNotReadableException ex) {
        log.debug("Corpo da requisição ilegível: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(corpo("Corpo da requisição inválido: confira o formato do JSON e os valores permitidos"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidacao(MethodArgumentNotValidException ex) {
        Map<String, String> erros = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(erro -> erros.put(erro.getField(), erro.getDefaultMessage()));
        Map<String, Object> corpo = corpo("Dados inválidos");
        corpo.put("erros", erros);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(corpo);
    }

    @ExceptionHandler(TokenGoogleInvalidoException.class)
    public ResponseEntity<Map<String, Object>> handleTokenInvalido(TokenGoogleInvalidoException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ResponseEntity<Map<String, Object>> handleCredenciaisInvalidas(CredenciaisInvalidasException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler(LoginBloqueadoException.class)
    public ResponseEntity<Map<String, Object>> handleLoginBloqueado(LoginBloqueadoException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getSegundosRestantes()))
                .body(corpo(ex.getMessage()));
    }

    @ExceptionHandler({ UsuarioNaoEncontradoException.class, UsuarioInativoException.class })
    public ResponseEntity<Map<String, Object>> handleAcessoNegado(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAcessoNegadoPorPerfil(HttpServletRequest request) {
        log.info("Acesso negado por perfil insuficiente: {} para {} {}",
                autenticadoParaLog(), request.getMethod(), request.getRequestURI());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(corpo("Acesso negado para o perfil atual"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler({ UsuarioNaoEncontradoPorIdException.class, ProdutoNaoEncontradoException.class,
            LocalArmazenamentoNaoEncontradoException.class, MovimentacaoNaoEncontradaException.class,
            MovimentacaoFotoNaoEncontradaException.class, CardapioNaoEncontradoException.class,
            RemetenteNaoEncontradoException.class, NotaNaoEncontradaException.class,
            NotaDocumentoNaoEncontradoException.class })
    public ResponseEntity<Map<String, Object>> handleNaoEncontradoPorId(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler({ EmailJaCadastradoException.class, AutoDesativacaoNaoPermitidaException.class,
            AutoRebaixamentoNaoPermitidoException.class, CardapioJaCadastradoException.class,
            ProdutoJaCadastradoException.class,
            SenhaLocalNaoPermitidaException.class,
            SaldoInsuficienteException.class, ProdutoComMovimentacoesException.class,
            ConviteNaoPermitidoException.class, RemetenteJaCadastradoException.class,
            RemetenteInativoException.class, NotaJaCadastradaException.class,
            MovimentacaoJaVinculadaException.class, NotaNaoPendenteException.class,
            AnonimizacaoNaoPermitidaException.class, UsuarioAnonimizadoException.class })
    public ResponseEntity<Map<String, Object>> handleConflito(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(corpo(ex.getMessage()));
    }

    // Lock otimista (@Version): outra operação alterou o mesmo registro antes. A mensagem do Hibernate
    // cita classe e chave, então o cliente recebe só uma mensagem genérica.
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleAlteracaoConcorrente(ObjectOptimisticLockingFailureException ex) {
        log.info("Alteração concorrente rejeitada: {}", ex.getPersistentClassName());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(corpo(
                "O registro foi alterado por outra operação ao mesmo tempo. Recarregue e tente novamente."));
    }

    // Rede de segurança (#486): os DTOs já limitam os campos às colunas, e os services traduzem os nomes
    // duplicados para 409. O que ainda escapar (texto ou número além da coluna, constraint) é dado inválido,
    // não erro do servidor. A mensagem do banco cita tabela, constraint e valores, então não vai ao cliente nem ao log.
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleIntegridadeDados(DataIntegrityViolationException ex) {
        log.warn("Dados recusados pelo banco: {}", ex.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(corpo(
                "Dados inválidos: confira o tamanho e o formato dos campos"));
    }

    @ExceptionHandler({ ArquivoInvalidoException.class, MaxUploadSizeExceededException.class })
    public ResponseEntity<Map<String, Object>> handleArquivoInvalido(Exception ex) {
        String mensagem = ex instanceof MaxUploadSizeExceededException
                ? "Arquivo excede o tamanho máximo permitido"
                : ex.getMessage();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(corpo(mensagem));
    }

    @ExceptionHandler({ DataValidadeInvalidaException.class, PeriodoInvalidoException.class,
            MovimentacaoNaoEntradaException.class, MovimentacoesRepetidasException.class,
            ProdutoRepetidoNoCardapioException.class, PaginacaoInvalidaException.class,
            ConfirmacaoObrigatoriaException.class })
    public ResponseEntity<Map<String, Object>> handleDataValidadeInvalida(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler(EnvioEmailException.class)
    public ResponseEntity<Map<String, Object>> handleEnvioEmail(EnvioEmailException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> handleParametroAusente(MissingServletRequestParameterException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(corpo("Parâmetro obrigatório ausente: " + ex.getParameterName()));
    }

    // Ex.: ?produtoId=abc ou ?dataInicio=10-01-2026. Sem isso, cairia no handler genérico como 500.
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTipoInvalido(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(corpo("Valor inválido para o parâmetro: " + ex.getName()));
    }

    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMetodoNaoSuportado(org.springframework.web.HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(corpo(ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception ex) {
        log.error("Erro interno não tratado: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(corpo("Erro interno"));
    }

    private Map<String, Object> corpo(String mensagem) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("timestamp", Instant.now().toString());
        corpo.put("mensagem", mensagem);
        return corpo;
    }

    private String autenticadoParaLog() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Usuario usuario) {
            return LogSeguro.email(usuario.getEmail());
        }
        return "desconhecido";
    }
}
