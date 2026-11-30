package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.model.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ConviteServiceImpl implements ConviteService {

    private static final String ASSUNTO = "[Gestão Refeitório] Você recebeu acesso ao sistema";
    private static final String ASSUNTO_SENHA_REDEFINIDA = "[Gestão Refeitório] Sua senha foi redefinida";

    private final EmailService emailService;
    private final String urlLogin;

    public ConviteServiceImpl(EmailService emailService, @Value("${email.convite.url-login}") String urlLogin) {
        this.emailService = emailService;
        this.urlLogin = urlLogin;
    }

    @Override
    public void enviarConvite(Usuario usuario) {
        String corpo = """
                Olá, %s!

                Você recebeu acesso ao sistema de Gestão de Estoque da Cozinha do IFPE Campus Belo Jardim, \
                com o perfil %s.

                Para entrar, acesse %s e clique em "Entrar com Google" usando esta mesma conta: %s

                Não é preciso criar senha: o acesso é feito só pela sua conta Google.
                """.formatted(usuario.getNome(), usuario.getPerfil(), urlLogin, usuario.getEmail());

        emailService.enviar(usuario.getEmail(), ASSUNTO, corpo);
    }

    @Override
    public void enviarConviteContaLocal(Usuario usuario, String senhaInicial) {
        String corpo = """
                Olá, %s!

                Você recebeu acesso ao sistema de Gestão de Estoque da Cozinha do IFPE Campus Belo Jardim, \
                com o perfil %s.

                Para entrar, acesse %s e use o login com e-mail e senha:

                E-mail: %s
                Senha: %s

                A senha foi gerada pelo sistema e só foi enviada para este e-mail; nem o administrador a conhece. \
                Guarde-a em local seguro e não a compartilhe. Se perdê-la, peça ao administrador uma senha nova.
                """.formatted(usuario.getNome(), usuario.getPerfil(), urlLogin, usuario.getEmail(), senhaInicial);

        emailService.enviar(usuario.getEmail(), ASSUNTO, corpo);
    }

    @Override
    public void enviarSenhaRedefinida(Usuario usuario, String senhaNova) {
        String corpo = """
                Olá, %s!

                A sua senha do sistema de Gestão de Estoque da Cozinha do IFPE Campus Belo Jardim \
                foi redefinida pelo administrador. A senha anterior deixou de funcionar.

                Para entrar, acesse %s e use o login com e-mail e senha:

                E-mail: %s
                Senha: %s

                A senha foi gerada pelo sistema e só foi enviada para este e-mail; nem o administrador a conhece. \
                Se você não pediu a troca, avise o administrador.
                """.formatted(usuario.getNome(), urlLogin, usuario.getEmail(), senhaNova);

        emailService.enviar(usuario.getEmail(), ASSUNTO_SENHA_REDEFINIDA, corpo);
    }
}
