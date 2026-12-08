package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AvisoContaServiceImplTest {

    @Mock
    private EmailService emailService;

    @InjectMocks
    private AvisoContaServiceImpl avisoContaService;

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setNome("Maria");
        usuario.setEmail("maria@ifpe.edu.br");
        usuario.setPerfil(Perfil.NUTRICIONISTA);
        return usuario;
    }

    @Test
    void deveAvisarATrocaDePerfilComOPerfilAnteriorEONovo() {
        avisoContaService.avisarPerfilAlterado(usuario(), Perfil.COZINHA);

        verify(emailService).enviar(eq("maria@ifpe.edu.br"), eq(AvisoContaServiceImpl.ASSUNTO_PERFIL_ALTERADO),
                contains("de COZINHA para NUTRICIONISTA"));
    }

    @Test
    void deveAvisarADesativacaoEARemocaoDeSenha() {
        Usuario usuario = usuario();

        avisoContaService.avisarContaDesativada(usuario);
        avisoContaService.avisarSenhaRemovida(usuario);

        verify(emailService).enviar(eq("maria@ifpe.edu.br"), eq(AvisoContaServiceImpl.ASSUNTO_CONTA_DESATIVADA),
                contains("foi desativada"));
        verify(emailService).enviar(eq("maria@ifpe.edu.br"), eq(AvisoContaServiceImpl.ASSUNTO_SENHA_REMOVIDA),
                contains("foi removida"));
    }

    @Test
    void falhaNoEnvioNaoDeveSubir() {
        doThrow(new EnvioEmailException(new RuntimeException("SMTP fora do ar")))
                .when(emailService).enviar(anyString(), anyString(), anyString());

        assertThatNoException().isThrownBy(() -> avisoContaService.avisarContaDesativada(usuario()));
    }
}
