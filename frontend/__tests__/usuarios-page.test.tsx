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
});
