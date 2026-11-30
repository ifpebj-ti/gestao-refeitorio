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

const BASE_URL = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080/api";

function obterHeaders(extra: Record<string, string> = {}): Record<string, string> {
  return {
    ...garantirSessaoAtiva("Sessão expirada. Faça login novamente."),
    ...extra,
  };
}

export interface MovimentacaoEntradaRequest {
  produtoId: string;
  localId: string;
  quantidade: number;
  data: string; // YYYY-MM-DD
  origem: "EXTERNA" | "AGROINDUSTRIA" | "AGROPECUARIA" | "INTERNA";
  valor: number;
  dataValidade?: string;
  fornecedor?: string;
  lote?: string;
}

export interface MovimentacaoSaidaRequest {
  produtoId: string;
  localId: string;
  quantidade: number;
  data: string; // YYYY-MM-DD
  tipoSaida: "CONSUMO" | "PERDA" | "DESCARTE" | "OUTRO";
}

export interface MovimentacaoResponse {
  id: string;
  produtoId: string;
  produtoNome?: string;
  localId: string;
  localNome?: string;
  tipo: "ENTRADA" | "SAIDA";
  quantidade: number;
  data: string;
  origem: "EXTERNA" | "AGROINDUSTRIA" | "AGROPECUARIA" | "INTERNA" | string;
  valor: number;
  tipoSaida?: "CONSUMO" | "PERDA" | "DESCARTE" | "OUTRO" | string;
  dataValidade?: string;
  saldoAtual?: number;
  responsavelNome?: string;
  responsavelEmail?: string;
  responsavelPerfil?: string;
  fornecedor?: string;
  lote?: string;
}

export const registrarEntradaApi = async (
  dados: MovimentacaoEntradaRequest,
  arquivoFoto?: File | null
): Promise<MovimentacaoResponse> => {
  const headersBase = obterHeaders();

  const url = `${BASE_URL}/movimentacoes/entrada`;

  const res = await fetch(url, {
    method: "POST",
    headers: {
      ...headersBase,
      "Content-Type": "application/json",
    },
    credentials: "include",
    body: JSON.stringify(dados),
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorText = await res.text();
    console.error(">>> Resposta de erro do backend:", res.status, errorText);
    throw new Error(`Erro na API (${res.status}): ${errorText || "Falha na requisição"}`);
  }

  const movimentacaoCriada: MovimentacaoResponse = await res.json();

  if (arquivoFoto && movimentacaoCriada?.id) {
    const MAX_SIZE = 5 * 1024 * 1024; // 5 MB
    const tiposPermitidos = ["image/jpeg", "image/png"];
    if (arquivoFoto.size > MAX_SIZE || !tiposPermitidos.includes(arquivoFoto.type)) {
      throw new Error("Arquivo de foto inválido. Permitido apenas imagens JPEG ou PNG de até 5 MB.");
    }

    const formData = new FormData();
    formData.append("arquivo", arquivoFoto);
    const resFoto = await fetch(`${BASE_URL}/movimentacoes/${movimentacaoCriada.id}/foto`, {
      method: "POST",
      headers: headersBase,
      credentials: "include",
      body: formData,
    });
    if (!resFoto.ok) {
      tratarSessaoExpiradaSe401(resFoto.status);
    }
  }

  return movimentacaoCriada;
};

export const registrarSaidaApi = async (
  dados: MovimentacaoSaidaRequest
): Promise<MovimentacaoResponse> => {
  const url = `${BASE_URL}/movimentacoes/saida`;

  const res = await fetch(url, {
    method: "POST",
    headers: obterHeaders({ "Content-Type": "application/json" }),
    credentials: "include",
    body: JSON.stringify(dados),
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorText = await res.text();
    console.error(">>> Resposta de erro do backend:", res.status, errorText);
    throw new Error(`Erro na API (${res.status}): ${errorText || "Falha na requisição"}`);
  }

  return await res.json();
};

export const listarHistoricoApi = async (): Promise<MovimentacaoResponse[]> => {
  const url = `${BASE_URL}/movimentacoes`;

  const res = await fetch(url, {
    method: "GET",
    headers: obterHeaders(),
    credentials: "include",
    cache: "no-store",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorText = await res.text();
    throw new Error(`Erro ao buscar histórico (${res.status}): ${errorText || "Falha na requisição"}`);
  }

  return await res.json();
};

export const listarHistoricoPaginado = async (
  params: PaginacaoParams = {}
): Promise<PaginaDTO<MovimentacaoResponse>> => {
  const page = params.page ?? 0;
  const size = params.size ?? 20;
  const query = montarQueryPaginacao({ page, size, sort: params.sort }).toString();
  const res = await fetch(`${BASE_URL}/movimentacoes?${query}`, {
    method: "GET",
    headers: obterHeaders(),
    credentials: "include",
    cache: "no-store",
  });

  if (!res.ok) {
    tratarSessaoExpiradaSe401(res.status);
    const errorText = await res.text();
    throw new Error(`Erro ao buscar histórico (${res.status}): ${errorText || "Falha na requisição"}`);
  }

  const data = await res.json();
  return normalizarPagina<MovimentacaoResponse>(data, page, size);
};