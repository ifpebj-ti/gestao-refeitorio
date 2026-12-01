package br.ifpe.gestaorefeitorio.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Respostas de download com cabeçalhos explícitos (#492): nome entre aspas e em {@code filename*},
 * {@code nosniff} para o navegador não reinterpretar o tipo e {@code no-store} para não guardar
 * relatórios, notas e fotos em cache. Não dependem dos cabeçalhos padrão do Spring Security.
 */
final class Downloads {

    private static final Map<String, String> EXTENSOES = Map.of(
            "application/pdf", "pdf",
            "image/jpeg", "jpg",
            "image/png", "png");

    private Downloads() {
    }

    static ResponseEntity<byte[]> anexo(byte[] conteudo, MediaType tipo, String nomeArquivo) {
        return resposta(conteudo, tipo, "attachment", nomeArquivo);
    }

    static ResponseEntity<byte[]> inline(byte[] conteudo, MediaType tipo, String nomeArquivo) {
        return resposta(conteudo, tipo, "inline", nomeArquivo);
    }

    /** Extensão a partir do content-type salvo; os uploads só aceitam pdf, jpeg e png. */
    static String extensao(String contentType) {
        return EXTENSOES.getOrDefault(contentType, "bin");
    }

    static String contentDisposition(String tipo, String nomeArquivo) {
        // O nome é sempre gerado pelo servidor; aspas e barras são removidas por garantia.
        String seguro = nomeArquivo.replaceAll("[\"\\\\\\r\\n]", "");
        String codificado = URLEncoder.encode(seguro, StandardCharsets.UTF_8).replace("+", "%20");
        return tipo + "; filename=\"" + seguro + "\"; filename*=UTF-8''" + codificado;
    }

    private static ResponseEntity<byte[]> resposta(byte[] conteudo, MediaType tipo, String disposicao,
            String nomeArquivo) {
        return ResponseEntity.ok()
                .contentType(tipo)
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(disposicao, nomeArquivo))
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(conteudo);
    }
}
