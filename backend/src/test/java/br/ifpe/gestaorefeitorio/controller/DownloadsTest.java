package br.ifpe.gestaorefeitorio.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

class DownloadsTest {

    @Test
    void anexoDeveTrazerNomeEntreAspasNosniffENoStore() {
        byte[] conteudo = {1, 2, 3};

        ResponseEntity<byte[]> resposta = Downloads.anexo(conteudo, MediaType.APPLICATION_PDF, "relatorio.pdf");

        HttpHeaders headers = resposta.getHeaders();
        assertThat(headers.getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"relatorio.pdf\"; filename*=UTF-8''relatorio.pdf");
        assertThat(headers.get("X-Content-Type-Options")).containsExactly("nosniff");
        assertThat(headers.getCacheControl()).isEqualTo("no-store");
        assertThat(headers.getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(resposta.getBody()).isSameAs(conteudo);
    }

    @Test
    void inlineDeveUsarDisposicaoInline() {
        ResponseEntity<byte[]> resposta = Downloads.inline(new byte[0], MediaType.IMAGE_PNG, "foto.png");

        assertThat(resposta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("inline; filename=\"foto.png\"");
    }

    @Test
    void nomeComAcentoDeveSerCodificadoEmFilenameAsterisco() {
        assertThat(Downloads.contentDisposition("attachment", "relatório mês.pdf"))
                .isEqualTo("attachment; filename=\"relatório mês.pdf\"; "
                        + "filename*=UTF-8''relat%C3%B3rio%20m%C3%AAs.pdf");
    }

    @Test
    void aspasEQuebrasDeLinhaNaoDevemEscaparDoCabecalho() {
        assertThat(Downloads.contentDisposition("inline", "a\"b\r\nc\\d.pdf"))
                .isEqualTo("inline; filename=\"abcd.pdf\"; filename*=UTF-8''abcd.pdf");
    }

    @Test
    void extensaoDeveVirDoContentType() {
        assertThat(Downloads.extensao("application/pdf")).isEqualTo("pdf");
        assertThat(Downloads.extensao("image/jpeg")).isEqualTo("jpg");
        assertThat(Downloads.extensao("image/png")).isEqualTo("png");
        assertThat(Downloads.extensao("text/html")).isEqualTo("bin");
    }
}
