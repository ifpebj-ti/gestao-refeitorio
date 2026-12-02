package br.ifpe.gestaorefeitorio.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class LogSeguroTest {

    private static final Path CODIGO = Path.of("src/main/java");
    private static final Pattern CHAMADA_DE_LOG = Pattern.compile("\\blog\\.(trace|debug|info|warn|error)\\(");
    private static final Pattern TEXTO_LITERAL = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"");
    // Expressão já mascarada, como LogSeguro.email(usuario.getEmail()), com até um nível de parênteses dentro.
    private static final Pattern JA_MASCARADO = Pattern.compile("LogSeguro\\.email\\((?:[^()]|\\([^()]*\\))*\\)");

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "maria.silva@ifpe.edu.br, m***@ifpe.edu.br",
            "a@gmail.com, a***@gmail.com",
            "'  Joao@IFPE.edu.br ', J***@IFPE.edu.br",
            "sem-arroba, ***",
            "@ifpe.edu.br, ***",
            "maria@, ***"
    })
    void deveMascararOEmailMantendoSoAPrimeiraLetraEODominio(String email, String esperado) {
        assertThat(LogSeguro.email(email)).isEqualTo(esperado);
    }

    @Test
    void emailNuloDeveSerOcultado() {
        assertThat(LogSeguro.email(null)).isEqualTo("***");
    }

    // Proteção contra regressão (#509): todo e-mail que entra num argumento de log passa pelo LogSeguro.
    @Test
    void nenhumLogDoCodigoPrincipalDeveRegistrarEmailSemMascara() throws IOException {
        List<String> semMascara = new ArrayList<>();
        try (Stream<Path> arquivos = Files.walk(CODIGO)) {
            for (Path arquivo : arquivos.filter(p -> p.toString().endsWith(".java")).toList()) {
                String fonte = Files.readString(arquivo, StandardCharsets.UTF_8);
                Matcher chamada = CHAMADA_DE_LOG.matcher(fonte);
                while (chamada.find()) {
                    String argumentos = TEXTO_LITERAL.matcher(argumentosDaChamada(fonte, chamada.end()))
                            .replaceAll("\"\"");
                    argumentos = JA_MASCARADO.matcher(argumentos).replaceAll("mascarado");
                    if (argumentos.toLowerCase().contains("mail") || argumentos.matches("(?s).*\\bdestinatario\\b.*")) {
                        semMascara.add(arquivo.getFileName() + ": " + argumentos.strip());
                    }
                }
            }
        }

        assertThat(semMascara).isEmpty();
    }

    // Do parêntese aberto do log até o que fecha a chamada, sem se confundir com parênteses dentro de texto.
    private static String argumentosDaChamada(String fonte, int inicio) {
        int nivel = 1;
        boolean emTexto = false;
        for (int i = inicio; i < fonte.length(); i++) {
            char c = fonte.charAt(i);
            if (emTexto) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    emTexto = false;
                }
            } else if (c == '"') {
                emTexto = true;
            } else if (c == '(') {
                nivel++;
            } else if (c == ')' && --nivel == 0) {
                return fonte.substring(inicio, i);
            }
        }
        return fonte.substring(inicio);
    }
}
