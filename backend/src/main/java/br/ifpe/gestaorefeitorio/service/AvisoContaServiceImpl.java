package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.exception.EnvioEmailException;
import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AvisoContaServiceImpl implements AvisoContaService {

    static final String ASSUNTO_PERFIL_ALTERADO = "[Gestão Refeitório] Seu perfil de acesso foi alterado";
    static final String ASSUNTO_CONTA_DESATIVADA = "[Gestão Refeitório] Sua conta foi desativada";
    static final String ASSUNTO_SENHA_REMOVIDA = "[Gestão Refeitório] Sua senha foi removida";

    private static final String RODAPE = "Se você não reconhece esta alteração, procure o administrador do sistema.";

    private final EmailService emailService;

    @Override
    public void avisarPerfilAlterado(Usuario usuario, Perfil perfilAnterior) {
        String corpo = """
                Olá, %s!

                O seu perfil no sistema de Gestão de Estoque da Cozinha do IFPE Campus Belo Jardim \
                foi alterado pelo administrador, de %s para %s.

                As sessões abertas foram encerradas: entre de novo para usar o sistema com o novo perfil.

                %s
                """.formatted(usuario.getNome(), perfilAnterior, usuario.getPerfil(), RODAPE);
        enviar(usuario, ASSUNTO_PERFIL_ALTERADO, corpo);
    }

    @Override
    public void avisarContaDesativada(Usuario usuario) {
        String corpo = """
                Olá, %s!

                A sua conta no sistema de Gestão de Estoque da Cozinha do IFPE Campus Belo Jardim \
                foi desativada pelo administrador. Você não consegue mais entrar no sistema até que ela seja reativada.

                %s
                """.formatted(usuario.getNome(), RODAPE);
        enviar(usuario, ASSUNTO_CONTA_DESATIVADA, corpo);
    }

    @Override
    public void avisarSenhaRemovida(Usuario usuario) {
        String corpo = """
                Olá, %s!

                A sua senha do sistema de Gestão de Estoque da Cozinha do IFPE Campus Belo Jardim \
                foi removida pelo administrador. Você não consegue entrar com e-mail e senha até receber uma senha nova.

                %s
                """.formatted(usuario.getNome(), RODAPE);
        enviar(usuario, ASSUNTO_SENHA_REMOVIDA, corpo);
    }

    // A alteração já foi feita e registrada na auditoria; um SMTP fora do ar não pode desfazê-la.
    private void enviar(Usuario usuario, String assunto, String corpo) {
        try {
            emailService.enviar(usuario.getEmail(), assunto, corpo);
        } catch (EnvioEmailException e) {
            log.warn("Aviso \"{}\" não enviado ao usuário {}", assunto, usuario.getId());
        }
    }
}
