export interface PaginaDTO<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface PaginacaoParams {
  page?: number;
  size?: number;
  sort?: string;
}

export function montarQueryPaginacao(
  params: PaginacaoParams = {},
  searchParams: URLSearchParams = new URLSearchParams()
): URLSearchParams {
  if (typeof params.page === "number") {
    searchParams.set("page", String(params.page));
  }
  if (typeof params.size === "number") {
    searchParams.set("size", String(params.size));
  }
  if (params.sort && params.sort.trim()) {
    searchParams.set("sort", params.sort.trim());
  }
  return searchParams;
}

export function isPaginaDTO<T>(valor: unknown): valor is PaginaDTO<T> {
  return (
    Boolean(valor) &&
    typeof valor === "object" &&
    Array.isArray((valor as PaginaDTO<T>).content) &&
    typeof (valor as PaginaDTO<T>).page === "number"
  );
}

export function normalizarPagina<T>(
  resposta: T[] | PaginaDTO<T>,
  page = 0,
  size = 20
): PaginaDTO<T> {
  if (isPaginaDTO<T>(resposta)) {
    return resposta;
  }
  const lista = Array.isArray(resposta) ? resposta : [];
  const totalElements = lista.length;
  const totalPages = Math.max(1, Math.ceil(totalElements / size));
  const inicio = page * size;
  return {
    content: lista.slice(inicio, inicio + size),
    page,
    size,
    totalElements,
    totalPages,
  };
}
