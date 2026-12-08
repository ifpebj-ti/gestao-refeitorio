package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.model.RegistroAuditoria;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.AcaoAuditoria;
import br.ifpe.gestaorefeitorio.repository.AuditoriaRepository;
import br.ifpe.gestaorefeitorio.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/** Quem fez a ação: o usuário autenticado, ou nenhum quando a ação parte da própria aplicação. */
@ExtendWith(MockitoExtension.class)
class AuditoriaServiceImplTest {

    @Mock
    private AuditoriaRepository auditoriaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private AuditoriaServiceImpl auditoriaService;

    private final UUID alvo = UUID.randomUUID();

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    private RegistroAuditoria registrado() {
        ArgumentCaptor<RegistroAuditoria> captor = ArgumentCaptor.forClass(RegistroAuditoria.class);
        verify(auditoriaRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void deveRegistrarOUsuarioAutenticadoComoAtor() {
        Usuario admin = new Usuario();
        admin.setId(UUID.randomUUID());
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(admin, null));

        auditoriaService.registrar(AcaoAuditoria.USUARIO_EDITADO, alvo, "nome alterado");

        assertThat(registrado().getAtorId()).isEqualTo(admin.getId());
    }

    // Ex.: o ADMIN inicial criado na subida da aplicação, sem ninguém logado.
    @Test
    void deveRegistrarSemAtorQuandoNinguemEstaAutenticado() {
        auditoriaService.registrar(AcaoAuditoria.USUARIO_CADASTRADO, alvo, null);

        RegistroAuditoria registro = registrado();
        assertThat(registro.getAtorId()).isNull();
        assertThat(registro.getAlvoId()).isEqualTo(alvo);
    }

    @Test
    void deveRegistrarSemAtorQuandoOPrincipalNaoEUmUsuarioDaAplicacao() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("outro-principal", null));

        auditoriaService.registrar(AcaoAuditoria.USUARIO_CADASTRADO, alvo, null);

        assertThat(registrado().getAtorId()).isNull();
    }
}
