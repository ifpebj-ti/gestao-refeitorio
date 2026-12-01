import { obterHeadersAutenticados } from "./authSession";

const API_BASE = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api";

// ============================================================================
// Cardápio Semanal (sincronizado com o backend — #504)
// ============================================================================

export async function buscarCardapioSemanal<T = unknown>(): Promise<T | null> {
  const res = await fetch(`${API_BASE}/cardapio-semanal`, {
    headers: obterHeadersAutenticados(),
    credentials: "include",
    cache: "no-store",
  });

  if (res.status === 204) return null;

  if (!res.ok) {
    throw new Error(`Erro ao carregar cardápio semanal (${res.status})`);
  }

  return res.json();
}

export async function salvarCardapioSemanal<T = unknown>(grade: T): Promise<T> {
  const res = await fetch(`${API_BASE}/cardapio-semanal`, {
    method: "PUT",
    headers: {
      "Content-Type": "application/json",
      ...obterHeadersAutenticados(),
    },
    credentials: "include",
    body: JSON.stringify(grade),
  });

  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.mensagem || `Erro ao salvar cardápio semanal (${res.status})`);
  }

  return res.json();
}

export async function buscarCardapioMural<T = unknown>(): Promise<T | null> {
  const res = await fetch(`${API_BASE}/cardapio-semanal/mural`, {
    cache: "no-store",
  });

  if (res.status === 204) return null;

  if (!res.ok) {
    throw new Error(`Erro ao carregar cardápio das TVs (${res.status})`);
  }

  return res.json();
}

// ============================================================================
// Cardápios Cadastrados (/api/cardapios — #452)
// ============================================================================

export interface ItemCardapioRequestDTO {
  produtoId: string;
  quantidadePorPessoa: number;
}

export interface CardapioRequestDTO {
  refeicao: string;
  data: string; // YYYY-MM-DD
  pessoasEstimadas: number;
  itens: ItemCardapioRequestDTO[];
}

export interface ItemCardapioResponseDTO {
  id: string;
  produtoId: string;
  produtoNome: string;
  quantidadePorPessoa: number;
  projecaoConsumo: number;
}

export interface CardapioResponseDTO {
  id: string;
  refeicao: string;
  data: string;
  pessoasEstimadas: number;
  itens: ItemCardapioResponseDTO[];
}

export async function listarCardapios(): Promise<CardapioResponseDTO[]> {
  const res = await fetch(`${API_BASE}/cardapios`, {
    headers: obterHeadersAutenticados(),
    credentials: "include",
    cache: "no-store",
  });

  if (!res.ok) {
    throw new Error(`Erro ao listar cardápios cadastrados (${res.status})`);
  }

  return res.json();
}

export async function cadastrarCardapio(
  payload: CardapioRequestDTO
): Promise<CardapioResponseDTO> {
  const res = await fetch(`${API_BASE}/cardapios`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...obterHeadersAutenticados(),
    },
    credentials: "include",
    body: JSON.stringify(payload),
  });

  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.mensagem || `Erro ao cadastrar cardápio (${res.status})`);
  }

  return res.json();
}

export async function editarCardapio(
  id: string,
  payload: CardapioRequestDTO
): Promise<CardapioResponseDTO> {
  const res = await fetch(`${API_BASE}/cardapios/${id}`, {
    method: "PUT",
    headers: {
      "Content-Type": "application/json",
      ...obterHeadersAutenticados(),
    },
    credentials: "include",
    body: JSON.stringify(payload),
  });

  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.mensagem || `Erro ao editar cardápio (${res.status})`);
  }

  return res.json();
}

export async function excluirCardapio(id: string): Promise<void> {
  const res = await fetch(`${API_BASE}/cardapios/${id}`, {
    method: "DELETE",
    headers: obterHeadersAutenticados(),
    credentials: "include",
  });

  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.mensagem || `Erro ao excluir cardápio (${res.status})`);
  }
}
