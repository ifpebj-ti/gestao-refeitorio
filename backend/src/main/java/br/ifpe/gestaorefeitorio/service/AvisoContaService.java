package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.model.Usuario;
import br.ifpe.gestaorefeitorio.model.enums.Perfil;

/**
 * Avisa por e-mail o dono da conta quando o ADMIN muda algo nela (#467). Falha no envio só fica no log:
 * o aviso não desfaz a alteração.
 */
public interface AvisoContaService {

    void avisarPerfilAlterado(Usuario usuario, Perfil perfilAnterior);

    void avisarContaDesativada(Usuario usuario);

    void avisarSenhaRemovida(Usuario usuario);
}
