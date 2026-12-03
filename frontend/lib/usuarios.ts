export type ProvedorAutenticacao = "GOOGLE" | "LOCAL";

export interface UsuarioDTO {
  id: string;
  nome: string;
  email: string;
  perfil: PerfilUsuario;
  ativo: boolean;
  criadoEm?: string;
  atualizadoEm?: string;
  primeiroAcessoEm?: string | null;
  possuiSenhaLocal?: boolean;
  provedorAutenticacao?: ProvedorAutenticacao;
  anonimizadoEm?: string | null;
  conviteEnviado?: boolean;
}

export interface UsuarioRequestDTO {
  nome: string;
  email: string;
  perfil: PerfilUsuario;
  provedorAutenticacao?: ProvedorAutenticacao;
}

export type PerfilUsuario = "ADMIN" | "NUTRICIONISTA" | "COZINHA";

const BASE_URL = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api";

import {
  garantirSessaoAtiva,
  tratarSessaoExpiradaSe401,
} from "./authSession";
import {
  PaginaDTO,
  PaginacaoParams,
  montarQueryPaginacao,
  normalizarPagina,
} from "./paginacao";

export interface UsuarioEdicaoDTO {
  nome: string;
  perfil: PerfilUsuario;
}

function obterHeaders(extra: Record<string, string> = {}): Record<string, string> {
  return garantirSessaoAtiva(
    "Sessão expirada. Faça login novamente como Administrador."
  ) && {
    ...garantirSessaoAtiva("Sessão expirada. Faça login novamente como Administrador."),
    ...extra,
  };
}

export async function listarUsuarios(): Promise<UsuarioDTO[]> {
  const res = await fetch(`${BASE_URL}/usuarios`, {
    headers: obterHeaders(),
    credentials: "include",
    cache: "no-store",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao listar usuários (${res.status})`
    );
  }

  return res.json();
}

export async function listarUsuariosPaginado(
  params: PaginacaoParams = {}
): Promise<PaginaDTO<UsuarioDTO>> {
  const page = params.page ?? 0;
  const size = params.size ?? 20;
  const query = montarQueryPaginacao({ page, size, sort: params.sort }).toString();
  const res = await fetch(`${BASE_URL}/usuarios?${query}`, {
    headers: obterHeaders(),
    credentials: "include",
    cache: "no-store",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao listar usuários (${res.status})`
    );
  }

  const data = await res.json();
  return normalizarPagina<UsuarioDTO>(data, page, size);
}

export async function cadastrarUsuario(
  dados: UsuarioRequestDTO
): Promise<UsuarioDTO> {
  const res = await fetch(`${BASE_URL}/usuarios`, {
    method: "POST",
    headers: obterHeaders({ "Content-Type": "application/json" }),
    credentials: "include",
    body: JSON.stringify(dados),
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao cadastrar usuário (${res.status})`
    );
  }

  return res.json();
}

export async function editarUsuario(
  id: string,
  dados: UsuarioEdicaoDTO
): Promise<UsuarioDTO> {
  const res = await fetch(`${BASE_URL}/usuarios/${id}`, {
    method: "PATCH",
    headers: obterHeaders({ "Content-Type": "application/json" }),
    credentials: "include",
    body: JSON.stringify(dados),
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao editar usuário (${res.status})`
    );
  }

  return res.json();
}

// O backend exige a confirmação explícita nas operações destrutivas (#467); a tela já pede a confirmação antes.
export async function desativarUsuario(id: string): Promise<UsuarioDTO> {
  const res = await fetch(`${BASE_URL}/usuarios/${id}/desativar?confirmacao=true`, {
    method: "PATCH",
    headers: obterHeaders(),
    credentials: "include",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao desativar usuário (${res.status})`
    );
  }

  return res.json();
}

export async function reativarUsuario(id: string): Promise<UsuarioDTO> {
  const res = await fetch(`${BASE_URL}/usuarios/${id}/reativar`, {
    method: "PATCH",
    headers: obterHeaders(),
    credentials: "include",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao reativar usuário (${res.status})`
    );
  }

  return res.json();
}

// Redefine a senha local sem corpo (#426): a nova senha é gerada pelo backend e enviada por e-mail.
export async function definirSenhaUsuario(id: string): Promise<void> {
  const res = await fetch(`${BASE_URL}/usuarios/${id}/senha`, {
    method: "PUT",
    headers: obterHeaders(),
    credentials: "include",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao definir senha do usuário (${res.status})`
    );
  }
}

export const redefinirSenhaUsuario = definirSenhaUsuario;

export async function reenviarConviteUsuario(id: string): Promise<void> {
  const res = await fetch(`${BASE_URL}/usuarios/${id}/convite`, {
    method: "POST",
    headers: obterHeaders(),
    credentials: "include",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao reenviar convite (${res.status})`
    );
  }
}

export async function removerSenhaUsuario(id: string): Promise<void> {
  const res = await fetch(`${BASE_URL}/usuarios/${id}/senha?confirmacao=true`, {
    method: "DELETE",
    headers: obterHeaders(),
    credentials: "include",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorData = await res.json().catch(() => null);
    throw new Error(
      errorData?.mensagem ||
        errorData?.message ||
        `Erro ao remover senha do usuário (${res.status})`
    );
  }
}
