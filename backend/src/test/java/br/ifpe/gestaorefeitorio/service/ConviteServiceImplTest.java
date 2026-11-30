package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ConviteServiceImplTest {

    private static final String URL_LOGIN = "https://gestao.exemplo/login";

    private final EmailService emailService = mock(EmailService.class);
    private final ConviteServiceImpl conviteService = new ConviteServiceImpl(emailService, URL_LOGIN);

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setNome("Carla");
        usuario.setEmail("carla@ifpe.edu.br");
        usuario.setPerfil(Perfil.COZINHA);
        return usuario;
    }

    private String corpoEnviado() {
        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq("carla@ifpe.edu.br"), eq("[Gestão Refeitório] Você recebeu acesso ao sistema"),
                corpo.capture());
        return corpo.getValue();
    }

    @Test
    void conviteDeContaLocalDeveTrazerLinkEmailESenha() {
        conviteService.enviarConviteContaLocal(usuario(), "SenhaGerada23456");

        assertThat(corpoEnviado())
                .contains("Olá, Carla!", "COZINHA", URL_LOGIN, "E-mail: carla@ifpe.edu.br", "Senha: SenhaGerada23456")
                .doesNotContain("Entrar com Google");
    }

    @Test
    void emailDeSenhaRedefinidaDeveTrazerASenhaNovaComAssuntoProprio() {
        conviteService.enviarSenhaRedefinida(usuario(), "SenhaNova2345678");

        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq("carla@ifpe.edu.br"), eq("[Gestão Refeitório] Sua senha foi redefinida"),
                corpo.capture());
        assertThat(corpo.getValue())
                .contains("Olá, Carla!", "foi redefinida pelo administrador", URL_LOGIN,
                        "E-mail: carla@ifpe.edu.br", "Senha: SenhaNova2345678", "avise o administrador");
    }

    @Test
    void conviteDeContaGoogleNaoDeveFalarEmSenha() {
        conviteService.enviarConvite(usuario());

        assertThat(corpoEnviado())
                .contains("Entrar com Google", URL_LOGIN, "carla@ifpe.edu.br")
                .doesNotContain("Senha:");
    }
}
