package br.ifpe.gestaorefeitorio.security;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.service.MonitoramentoLeituraService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class MonitoramentoLeituraFilter extends OncePerRequestFilter {
    private static final Pattern SENSIVEL = Pattern.compile(
            "^/api/(usuarios|produtos|relatorios|movimentacoes|notas)(?:/.*)?$");
    private static final Pattern IDENTIFICADOR = Pattern.compile(
            "/([0-9a-fA-F-]{16,}|[0-9]+)(?:/|$)");
    private final MonitoramentoLeituraService monitoramento;

    MonitoramentoLeituraFilter(MonitoramentoLeituraService monitoramento) {
        this.monitoramento = monitoramento;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"GET".equals(request.getMethod()) || !SENSIVEL.matcher(request.getRequestURI()).matches();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(request, response);
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Usuario usuario) {
            String rota = normalizar(request.getRequestURI());
            monitoramento.registrar(usuario.getId().toString(), origem(request), rota,
                    recursoAnonimizado(request.getRequestURI()), response.getStatus(),
                    MDC.get("correlation_id"));
        }
    }

    private static String normalizar(String uri) {
        return IDENTIFICADOR.matcher(uri).replaceAll("/{id}/").replaceAll("/$", "");
    }

    private static String origem(HttpServletRequest request) {
        String encaminhado = request.getHeader("X-Forwarded-For");
        return encaminhado == null || encaminhado.isBlank()
                ? request.getRemoteAddr() : encaminhado.split(",", 2)[0].trim();
    }

    private static String recursoAnonimizado(String uri) {
        Matcher matcher = IDENTIFICADOR.matcher(uri);
        if (!matcher.find()) return null;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(matcher.group(1).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
