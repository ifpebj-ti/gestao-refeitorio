import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import GestaoUsuariosPage from "@/app/(admin)/usuarios/page";
import * as usuariosApi from "@/lib/usuarios";

const mockPush = vi.fn();
let mockAuthState = {
  autenticado: true,
  carregando: false,
  perfil: "ADMIN" as "ADMIN" | "NUTRICIONISTA" | "COZINHA",
  usuario: {
    nome: "Raphaela Samille",
    email: "samramalho4@gmail.com",
    perfil: "ADMIN" as const,
  },
};

vi.mock("next/navigation", () => ({
  useRouter: () => ({
    push: mockPush,
    replace: vi.fn(),
  }),
}));

vi.mock("@/app/context/AuthContext", () => ({
  useAuth: () => mockAuthState,
}));

const usuariosMock: usuariosApi.UsuarioDTO[] = [
  {
    id: "u1",
    nome: "Raphaela Samille",
    email: "samramalho4@gmail.com",
    perfil: "ADMIN",
    ativo: true,
    criadoEm: "2026-11-14T10:00:00Z",
    possuiSenhaLocal: false,
    provedorAutenticacao: "GOOGLE",
  },
  {
    id: "u2",
    nome: "Sami Cozinheira",
    email: "cozinha@ifpe.edu.br",
    perfil: "COZINHA",
    ativo: true,
    criadoEm: "2026-11-14T10:00:00Z",
    possuiSenhaLocal: true,
    provedorAutenticacao: "LOCAL",
  },
  {
    id: "u3",
    nome: "Raphinha Nutri",
    email: "nutri@ifpe.edu.br",
    perfil: "NUTRICIONISTA",
    ativo: false,
    criadoEm: "2026-10-16T10:00:00Z",
    possuiSenhaLocal: false,
    provedorAutenticacao: "LOCAL",
    anonimizadoEm: null,
  },
  {
    id: "u4-anon",
    nome: "Conta Anonimizada",
    email: "anon@ifpe.edu.br",
    perfil: "COZINHA",
    ativo: false,
    criadoEm: "2026-10-10T10:00:00Z",
    possuiSenhaLocal: false,
    provedorAutenticacao: "GOOGLE",
    anonimizadoEm: "2026-12-01T10:00:00Z",
  },
];

describe("Página de Gestão de Usuários e Senhas Locais (ADMIN)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "ADMIN",
      usuario: {
        nome: "Raphaela Samille",
        email: "samramalho4@gmail.com",
        perfil: "ADMIN",
      },
    };
    vi.spyOn(usuariosApi, "listarUsuarios").mockResolvedValue(usuariosMock);
    vi.spyOn(usuariosApi, "listarUsuariosPaginado").mockResolvedValue({
      content: usuariosMock,
      page: 0,
      size: 20,
      totalElements: 25,
      totalPages: 2,
    });
    vi.spyOn(usuariosApi, "cadastrarUsuario").mockResolvedValue({
      id: "u4",
      nome: "Novo Usuário",
      email: "novo@ifpe.edu.br",
      perfil: "NUTRICIONISTA",
      ativo: true,
      possuiSenhaLocal: false,
    });
    vi.spyOn(usuariosApi, "editarUsuario").mockResolvedValue(usuariosMock[1]);
    vi.spyOn(usuariosApi, "desativarUsuario").mockResolvedValue({
      ...usuariosMock[1],
      ativo: false,
    });
    vi.spyOn(usuariosApi, "reativarUsuario").mockResolvedValue({
      ...usuariosMock[2],
      ativo: true,
    });
    vi.spyOn(usuariosApi, "definirSenhaUsuario").mockResolvedValue(undefined);
    vi.spyOn(usuariosApi, "removerSenhaUsuario").mockResolvedValue(undefined);
  });

  it("redireciona para /consumo quando o usuário autenticado não é ADMIN", async () => {
    mockAuthState.perfil = "COZINHA";
    render(<GestaoUsuariosPage />);

    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/consumo");
    });
  });

  it("lista usuários com perfis simplificados (Admin, Cozinha, Nutri), indicador de senha (Sim/Não) e filtra resultados", async () => {
    render(<GestaoUsuariosPage />);

    await waitFor(() => {
      expect(screen.getByText("Raphaela Samille")).toBeInTheDocument();
    });

    expect(screen.getByText("Admin")).toBeInTheDocument();
    expect(screen.getByText("Sami Cozinheira")).toBeInTheDocument();
    expect(screen.getByText("Nutri")).toBeInTheDocument();
    expect(screen.getByText("Sim")).toBeInTheDocument();
    expect(screen.getAllByText("Não").length).toBeGreaterThanOrEqual(2);
    // Usuário GOOGLE oculta ações de senha (#424)
    expect(screen.getAllByText("Exclusivo Google").length).toBeGreaterThanOrEqual(1);

    // Paginação (#453): avançar para página 2 e voltar
    fireEvent.click(screen.getByRole("button", { name: /Próxima/i }));
    await waitFor(() => {
      expect(usuariosApi.listarUsuariosPaginado).toHaveBeenCalledWith(
        expect.objectContaining({ page: 1, size: 20 })
      );
    });

    // Filtrar por busca
    const inputBusca = screen.getByPlaceholderText("Buscar por nome ou e-mail...");
    fireEvent.change(inputBusca, { target: { value: "Sami Cozinheira" } });
    expect(screen.getByText("Sami Cozinheira")).toBeInTheDocument();
    expect(screen.queryByText("Raphinha Nutri")).not.toBeInTheDocument();

    fireEvent.change(inputBusca, { target: { value: "" } });

    // Filtrar por status INATIVOS
    fireEvent.change(screen.getByDisplayValue("Todos os Status"), {
      target: { value: "INATIVOS" },
    });
    expect(screen.getByText("Raphinha Nutri")).toBeInTheDocument();
    expect(screen.queryByText("Sami Cozinheira")).not.toBeInTheDocument();
  });

  it("confirma envio de nova senha por e-mail no modal Definir/Redefinir Senha (#426)", async () => {
    render(<GestaoUsuariosPage />);

    await waitFor(() => {
      expect(screen.getByText("Raphinha Nutri")).toBeInTheDocument();
    });

    const botoesDefinir = screen.getAllByText("Definir senha");
    fireEvent.click(botoesDefinir[0]);

    expect(screen.getByText("Definir Senha Local")).toBeInTheDocument();
    expect(
      screen.getByText(/Uma nova senha será gerada automaticamente/i)
    ).toBeInTheDocument();

    fireEvent.submit(screen.getByText("Enviar Nova Senha").closest("form")!);

    await waitFor(() => {
      expect(usuariosApi.definirSenhaUsuario).toHaveBeenCalledWith("u3");
    });
  });

  it("permite remover senha local a partir do modal Redefinir Senha", async () => {
    render(<GestaoUsuariosPage />);

    await waitFor(() => {
      expect(screen.getByText("Sami Cozinheira")).toBeInTheDocument();
    });

    // Sami Cozinheira possuiSenhaLocal = true -> botão Redefinir senha
    fireEvent.click(screen.getByText("Redefinir senha"));
    expect(screen.getByText("Redefinir Senha Local")).toBeInTheDocument();

    // Clicar em Remover senha dentro do modal
    fireEvent.click(screen.getByText("Remover senha"));
    expect(screen.getByText("Remover Senha Local")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Remover Senha"));

    await waitFor(() => {
      expect(usuariosApi.removerSenhaUsuario).toHaveBeenCalledWith("u2");
    });
  });

  it("cadastra novo usuário local informando envio por e-mail (#425), edita e desativa usuário", async () => {
    render(<GestaoUsuariosPage />);

    await waitFor(() => {
      expect(screen.getByText("Raphaela Samille")).toBeInTheDocument();
    });

    // Abrir modal Novo Usuário
    fireEvent.click(screen.getByText("Novo Usuário"));
    fireEvent.change(screen.getByPlaceholderText("Ex: Dra. Juliana Menezes"), {
      target: { value: "Dra. Juliana" },
    });
    fireEvent.change(
      screen.getByPlaceholderText("exemplo@gmail.com ou @ifpe.edu.br"),
      { target: { value: "juliana@ifpe.edu.br" } }
    );

    // Selecionar Senha Local e validar aviso de envio por e-mail (sem campo manual de senha)
    fireEvent.click(screen.getByText("Senha Local"));
    expect(
      screen.getByText(/A senha inicial será gerada automaticamente pelo sistema/i)
    ).toBeInTheDocument();

    fireEvent.submit(screen.getByText("Salvar Usuário").closest("form")!);

    await waitFor(() => {
      expect(usuariosApi.cadastrarUsuario).toHaveBeenCalledWith(
        expect.objectContaining({
          nome: "Dra. Juliana",
          email: "juliana@ifpe.edu.br",
          provedorAutenticacao: "LOCAL",
        })
      );
      expect(usuariosApi.definirSenhaUsuario).not.toHaveBeenCalled();
    });

    // Editar usuário
    const botoesEditar = screen.getAllByTitle("Editar usuário");
    fireEvent.click(botoesEditar[1]);
    fireEvent.submit(screen.getByText("Salvar Alterações").closest("form")!);

    await waitFor(() => {
      expect(usuariosApi.editarUsuario).toHaveBeenCalled();
    });

    // Desativar usuário
    const botoesDesativar = screen.getAllByTitle("Desativar usuário");
    fireEvent.click(botoesDesativar[0]);
    fireEvent.click(screen.getByText("Confirmar Desativação"));

    await waitFor(() => {
      expect(usuariosApi.desativarUsuario).toHaveBeenCalledWith("u2");
    });
  });

  it("reativa usuário inativo com confirmação e oculta botão para conta anonimizada (#560)", async () => {
    render(<GestaoUsuariosPage />);

    await waitFor(() => {
      expect(screen.getByText("Raphinha Nutri")).toBeInTheDocument();
      expect(screen.getByText("Conta Anonimizada")).toBeInTheDocument();
    });

    // Apenas u3 (inativo não anonimizado) exibe o botão Reativar
    const botoesReativar = screen.getAllByTitle("Reativar usuário");
    expect(botoesReativar).toHaveLength(1);

    fireEvent.click(botoesReativar[0]);
    expect(screen.getByText("Reativar Usuário")).toBeInTheDocument();
    fireEvent.click(screen.getByText("Confirmar Reativação"));

    await waitFor(() => {
      expect(usuariosApi.reativarUsuario).toHaveBeenCalledWith("u3");
      expect(
        screen.getByText(/Usuário "Raphinha Nutri" reativado com sucesso!/i)
      ).toBeInTheDocument();
    });
  });

  it("exibe erro ao falhar listagem de usuários e erro 409 ao reativar conta anonimizada", async () => {
    vi.spyOn(usuariosApi, "listarUsuariosPaginado").mockRejectedValueOnce(
      new Error("Erro 403: Sem permissão")
    );
    const { unmount } = render(<GestaoUsuariosPage />);
    await waitFor(() => {
      expect(screen.getByText(/Erro 403: Sem permissão/i)).toBeInTheDocument();
    });
    unmount();

    vi.spyOn(usuariosApi, "reativarUsuario").mockRejectedValueOnce(
      new Error("Conta anonimizada não pode ser reativada (409)")
    );
    render(<GestaoUsuariosPage />);
    await waitFor(() => {
      expect(screen.getByText("Raphinha Nutri")).toBeInTheDocument();
    });

    fireEvent.click(screen.getAllByTitle("Reativar usuário")[0]);
    fireEvent.click(screen.getByText("Confirmar Reativação"));

    await waitFor(() => {
      expect(
        screen.getByText(/Conta anonimizada não pode ser reativada \(409\)/i)
      ).toBeInTheDocument();
    });
  });

  it("redireciona perfil não-ADMIN e valida campos obrigatórios no cadastro de usuário", async () => {
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Nutri", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" as never },
    };
    const { unmount } = render(<GestaoUsuariosPage />);
    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/consumo");
    });
    unmount();

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "ADMIN",
      usuario: { nome: "Admin", email: "a@ifpe.edu.br", perfil: "ADMIN" },
    };
    render(<GestaoUsuariosPage />);
    await waitFor(() => {
      expect(screen.getByText("Raphinha Nutri")).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole("button", { name: /Novo Usuário/i }));
    const formCadastro = document.querySelector("form")!;
    fireEvent.submit(formCadastro);
    expect(screen.getByText(/Preencha todos os campos obrigatórios\./i)).toBeInTheDocument();

    // Fechar modal, filtrar por busca e testar redefinir/remover senha
    fireEvent.click(screen.getByRole("button", { name: /Cancelar/i }));
    const buscaInput = screen.getByPlaceholderText(/Buscar/i);
    fireEvent.change(buscaInput, { target: { value: "Sami" } });
    expect(screen.getByText("Sami Cozinheira")).toBeInTheDocument();
    fireEvent.change(buscaInput, { target: { value: "" } });

    const btnRedefinir = screen.queryAllByTitle(/Definir senha local|Redefinir senha/i)[0];
    if (btnRedefinir) {
      fireEvent.click(btnRedefinir);
      const btnsConfirmarSenha = screen.queryAllByRole("button", {
        name: /Gerar Nova Senha|Definir Senha/i,
      });
      if (btnsConfirmarSenha.length > 0) {
        fireEvent.click(btnsConfirmarSenha[btnsConfirmarSenha.length - 1]);
      }
    }

    const btnRemoverSenha = screen.queryAllByTitle(/Remover senha/i)[0];
    if (btnRemoverSenha) {
      fireEvent.click(btnRemoverSenha);
      const btnsConfirmarRem = screen.queryAllByRole("button", {
        name: /Confirmar Remoção|Remover Senha/i,
      });
      if (btnsConfirmarRem.length > 0) {
        fireEvent.click(btnsConfirmarRem[btnsConfirmarRem.length - 1]);
      }
    }

    // Filtrar por perfil e status + validar erro na edição de usuário
    const selects = document.querySelectorAll("select");
    selects.forEach((sel) => {
      if (sel.querySelector('option[value="COZINHA"]')) {
        fireEvent.change(sel, { target: { value: "COZINHA" } });
        fireEvent.change(sel, { target: { value: "TODOS" } });
      }
    });

    const btnEditar = screen.getAllByTitle("Editar usuário")[0];
    fireEvent.click(btnEditar);
    const inputNomeEdicao = screen.getByDisplayValue("Raphaela Samille");
    fireEvent.change(inputNomeEdicao, { target: { value: "" } });
    fireEvent.submit(inputNomeEdicao.closest("form")!);
    expect(screen.getByText(/O nome é obrigatório\./i)).toBeInTheDocument();
  });

  it("trata erros de API ao cadastrar (409), desativar e definir senha na GestaoUsuariosPage (#569)", async () => {
    vi.spyOn(usuariosApi, "cadastrarUsuario").mockRejectedValueOnce(
      new Error("E-mail já cadastrado (409)")
    );
    vi.spyOn(usuariosApi, "desativarUsuario").mockRejectedValueOnce(
      new Error("Não é possível desativar o próprio usuário")
    );
    vi.spyOn(usuariosApi, "definirSenhaUsuario").mockRejectedValueOnce(
      new Error("Erro ao redefinir senha")
    );

    render(<GestaoUsuariosPage />);
    await waitFor(() => {
      expect(screen.getByText("Raphaela Samille")).toBeInTheDocument();
    });

    // Erro 409 ao cadastrar
    fireEvent.click(screen.getByRole("button", { name: /Novo Usuário/i }));
    const inputNome = screen.getByPlaceholderText("Ex: Dra. Juliana Menezes");
    const inputEmail = screen.getByPlaceholderText("exemplo@gmail.com ou @ifpe.edu.br");
    fireEvent.change(inputNome, { target: { value: "Novo Teste" } });
    fireEvent.change(inputEmail, { target: { value: "novo@ifpe.edu.br" } });
    fireEvent.submit(inputNome.closest("form")!);

    await waitFor(() => {
      expect(screen.getByText(/E-mail já cadastrado \(409\)/i)).toBeInTheDocument();
    });
    fireEvent.click(screen.getByRole("button", { name: /^Cancelar$/i }));

    // Erro ao desativar
    fireEvent.click(screen.getAllByTitle("Desativar usuário")[0]);
    fireEvent.click(screen.getByText("Confirmar Desativação"));
    await waitFor(() => {
      expect(
        screen.getByText(/Não é possível desativar o próprio usuário/i)
      ).toBeInTheDocument();
    });

    // Erro ao definir senha
    const botoesDefinir = screen.queryAllByText("Definir senha");
    if (botoesDefinir.length > 0) {
      fireEvent.click(botoesDefinir[0]);
      fireEvent.submit(screen.getByText("Enviar Nova Senha").closest("form")!);
      await waitFor(() => {
        expect(screen.getByText(/Erro ao redefinir senha/i)).toBeInTheDocument();
      });
    }

    // Cancelar no modal Remover Senha Local
    const btnsCancelar = screen.queryAllByRole("button", { name: /^Cancelar$/i });
    if (btnsCancelar.length > 0) fireEvent.click(btnsCancelar[btnsCancelar.length - 1]);
    const btnRedef = screen.queryByText("Redefinir senha");
    if (btnRedef) {
      fireEvent.click(btnRedef);
      const btnRem = screen.queryByRole("button", { name: /Remover Senha/i });
      if (btnRem) {
        fireEvent.click(btnRem);
        const btnCancelRem = screen.queryAllByRole("button", { name: /^Cancelar$/i });
        if (btnCancelRem.length > 0) {
          fireEvent.click(btnCancelRem[btnCancelRem.length - 1]);
        }
      }
    }
  });

  it("cobre conviteEnviado=false e fallbacks de erro não-Error em UsuariosPage (#588)", async () => {
    vi.spyOn(usuariosApi, "cadastrarUsuario")
      .mockResolvedValueOnce({
        id: "u-conv",
        nome: "Sem Email",
        email: "sememail@ifpe.edu.br",
        perfil: "COZINHA",
        ativo: true,
        conviteEnviado: false,
      } as never)
      .mockRejectedValueOnce("falha_cad");
    vi.spyOn(usuariosApi, "editarUsuario").mockRejectedValueOnce("falha_edit");

    render(<GestaoUsuariosPage />);
    await waitFor(() => expect(screen.getByText("Novo Usuário")).toBeInTheDocument());

    // Cadastro LOCAL com conviteEnviado: false
    fireEvent.click(screen.getByText("Novo Usuário"));
    fireEvent.change(screen.getByPlaceholderText("Ex: Dra. Juliana Menezes"), { target: { value: "Sem Email" } });
    fireEvent.change(screen.getByPlaceholderText("exemplo@gmail.com ou @ifpe.edu.br"), { target: { value: "sememail@ifpe.edu.br" } });
    fireEvent.click(screen.getByText("Senha Local"));
    fireEvent.submit(screen.getByText("Salvar Usuário").closest("form")!);
    await waitFor(() =>
      expect(screen.getByText(/não foi possível enviar o e-mail com a senha inicial/i)).toBeInTheDocument()
    );

    // Erro não-Error ao cadastrar
    fireEvent.click(screen.getByText("Novo Usuário"));
    fireEvent.change(screen.getByPlaceholderText("Ex: Dra. Juliana Menezes"), { target: { value: "Erro Cad" } });
    fireEvent.change(screen.getByPlaceholderText("exemplo@gmail.com ou @ifpe.edu.br"), { target: { value: "errocad@ifpe.edu.br" } });
    fireEvent.submit(screen.getByText("Salvar Usuário").closest("form")!);
    await waitFor(() => expect(screen.getByText(/Erro ao cadastrar usuário/i)).toBeInTheDocument());
    fireEvent.click(screen.getByRole("button", { name: /^Cancelar$/i }));

    // Erro não-Error ao editar
    const btnEditar = screen.getAllByTitle("Editar usuário")[1];
    fireEvent.click(btnEditar);
    fireEvent.submit(screen.getByText("Salvar Alterações").closest("form")!);
    await waitFor(() => expect(screen.getByText(/Erro ao atualizar usuário/i)).toBeInTheDocument());
  });

  it("cobre redirecionamentos de perfil, filtro ATIVOS e erro não-Error no carregarLista (#588)", async () => {
    mockAuthState = { autenticado: false, carregando: false, perfil: "COZINHA", usuario: { nome: "", email: "", perfil: "COZINHA" as never } };
    const r0 = render(<GestaoUsuariosPage />);
    await waitFor(() => expect(mockPush).toHaveBeenCalledWith("/"));
    r0.unmount();

    mockAuthState = { autenticado: true, carregando: false, perfil: "COZINHA", usuario: { nome: "C", email: "c@ifpe.edu.br", perfil: "COZINHA" as never } };
    const r1 = render(<GestaoUsuariosPage />);
    await waitFor(() => expect(mockPush).toHaveBeenCalledWith("/consumo"));
    r1.unmount();

    mockAuthState = { autenticado: true, carregando: false, perfil: "ADMIN", usuario: { nome: "A", email: "a@ifpe.edu.br", perfil: "ADMIN" as never } };
    vi.spyOn(usuariosApi, "listarUsuariosPaginado").mockRejectedValueOnce("falha_lista");
    const r2 = render(<GestaoUsuariosPage />);
    await waitFor(() => expect(screen.getByText(/Erro ao carregar lista de usuários/i)).toBeInTheDocument());
    r2.unmount();

    vi.spyOn(usuariosApi, "desativarUsuario").mockRejectedValueOnce("falha_desat");
    render(<GestaoUsuariosPage />);
    await waitFor(() => expect(screen.getByDisplayValue("Todos os Status")).toBeInTheDocument());
    fireEvent.change(screen.getByDisplayValue("Todos os Status"), { target: { value: "ATIVOS" } });

    const btnDesat = screen.getAllByTitle("Desativar usuário")[0];
    fireEvent.click(btnDesat);
    fireEvent.click(screen.getByText("Confirmar Desativação"));
    await waitFor(() => expect(screen.getByText(/Erro ao desativar usuário/i)).toBeInTheDocument());
  });
});
