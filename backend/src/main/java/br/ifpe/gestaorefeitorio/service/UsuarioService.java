package br.ifpe.gestaorefeitorio.service;

import br.ifpe.gestaorefeitorio.dto.PaginaDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioEdicaoDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioRequestDTO;
import br.ifpe.gestaorefeitorio.dto.UsuarioResponseDTO;
import br.ifpe.gestaorefeitorio.model.Usuario;

import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface UsuarioService {
    UsuarioResponseDTO cadastrar(UsuarioRequestDTO request);

    List<UsuarioResponseDTO> listarTodos();

    /** Listagem paginada no banco (#487). */
    PaginaDTO<UsuarioResponseDTO> listar(Pageable paginacao);

    UsuarioResponseDTO buscarPorId(UUID id);

    /** Recusa (409) a edição que tire do próprio ADMIN autenticado o perfil de administrador (#471). */
    UsuarioResponseDTO editar(UUID id, UsuarioEdicaoDTO request, Usuario adminAutenticado);

    /** Exige confirmado=true (400 sem ela) e avisa o dono da conta por e-mail (#467). */
    UsuarioResponseDTO desativar(UUID id, Usuario adminAutenticado, boolean confirmado);

    /** Volta a liberar o acesso de um usuário desativado. Idempotente (#471). */
    UsuarioResponseDTO reativar(UUID id, Usuario adminAutenticado);

    void reenviarConvite(UUID id);

    /**
     * Gera uma senha nova para a conta local, envia ao e-mail do usuário e libera o bloqueio de tentativas (#463).
     * O ADMIN não escolhe nem vê a senha. Se o e-mail falhar, nada muda e a falha sobe (503).
     */
    void redefinirSenha(UUID id, Usuario adminAutenticado);

    /**
     * Remove a senha local: a conta fica sem acesso até ganhar uma senha nova. Idempotente (#367).
     * Exige confirmado=true (400 sem ela) e avisa o dono da conta por e-mail quando havia senha (#467).
     */
    void removerSenha(UUID id, Usuario adminAutenticado, boolean confirmado);

    /**
     * Anonimiza uma conta desativada (#470): nome e e-mail substituídos, senha apagada e sessões encerradas.
     * Movimentações, notas e cardápios continuam ligados ao mesmo ID. Não tem volta.
     */
    UsuarioResponseDTO anonimizar(UUID id, Usuario adminAutenticado);
}
