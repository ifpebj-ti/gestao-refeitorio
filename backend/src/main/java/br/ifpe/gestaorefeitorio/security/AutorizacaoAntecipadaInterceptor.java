package br.ifpe.gestaorefeitorio.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authorization.method.PreAuthorizeAuthorizationManager;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.util.SimpleMethodInvocation;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Avalia o {@code @PreAuthorize} do controller antes da leitura do corpo e do {@code @Valid} (#490). Sem isso, um
 * perfil sem permissão recebia 400 com as mensagens de validação, que revelam a estrutura do endpoint, em vez de 403.
 * Usa a mesma anotação do controller, que continua sendo avaliada de novo na chamada do método.
 */
@Component
public class AutorizacaoAntecipadaInterceptor implements HandlerInterceptor {

    private final PreAuthorizeAuthorizationManager autorizacao = new PreAuthorizeAuthorizationManager();

    public AutorizacaoAntecipadaInterceptor(ApplicationContext contexto) {
        autorizacao.setApplicationContext(contexto);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod metodo) {
            // Os @PreAuthorize do projeto só checam o perfil, então os argumentos ainda não resolvidos não fazem falta.
            // A negação lança AccessDeniedException, que o GlobalExceptionHandler responde com 403.
            autorizacao.verify(() -> SecurityContextHolder.getContext().getAuthentication(),
                    new SimpleMethodInvocation(metodo.getBean(), metodo.getMethod()));
        }
        return true;
    }
}
