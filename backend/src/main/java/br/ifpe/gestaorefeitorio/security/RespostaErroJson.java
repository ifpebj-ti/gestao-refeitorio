package br.ifpe.gestaorefeitorio.security;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Erros escritos pela cadeia de filtros (401, 403 do CSRF e 429 do limite de requisições), que acontecem antes
 * do Spring MVC e por isso não passam pelo GlobalExceptionHandler. Mesmo formato dele (timestamp + mensagem),
 * com o UTF-8 declarado em vez de depender do padrão do servlet (#491).
 */
@Component
@RequiredArgsConstructor
public class RespostaErroJson {

    private static final String CONTENT_TYPE_JSON_UTF8 = MediaType.APPLICATION_JSON_VALUE + ";charset=UTF-8";

    private final JsonMapper jsonMapper;

    public void escrever(HttpServletResponse response, int status, String mensagem) throws IOException {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("timestamp", Instant.now().toString());
        corpo.put("mensagem", mensagem);

        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(CONTENT_TYPE_JSON_UTF8);
        response.getWriter().write(jsonMapper.writeValueAsString(corpo));
    }
}
