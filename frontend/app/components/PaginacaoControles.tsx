"use client";

import { ChevronLeft, ChevronRight } from "lucide-react";

interface PaginacaoControlesProps {
  page: number;
  totalPages: number;
  totalElements: number;
  onPageChange: (novaPagina: number) => void;
  carregando?: boolean;
  itemLabel?: string;
}

export default function PaginacaoControles({
  page,
  totalPages,
  totalElements,
  onPageChange,
  carregando = false,
  itemLabel = "registros",
}: PaginacaoControlesProps) {
  const totalPaginasSeguro = Math.max(1, totalPages);
  const temAnterior = page > 0;
  const temProxima = page + 1 < totalPaginasSeguro;

  if (totalElements === 0 && totalPaginasSeguro <= 1) {
    return null;
  }

  return (
    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 px-4 py-3 bg-slate-50/70 border-t border-slate-200 text-xs text-slate-600 rounded-b-2xl">
      <span className="font-medium">
        {totalElements} {itemLabel} • Página <strong>{page + 1}</strong> de{" "}
        <strong>{totalPaginasSeguro}</strong>
      </span>

      <div className="flex items-center gap-2 self-end sm:self-auto">
        <button
          type="button"
          onClick={() => onPageChange(page - 1)}
          disabled={!temAnterior || carregando}
          className="inline-flex items-center gap-1 px-3 py-1.5 bg-white border border-slate-300 rounded-lg font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-40 disabled:cursor-not-allowed transition-colors cursor-pointer"
        >
          <ChevronLeft className="w-3.5 h-3.5" />
          <span>Anterior</span>
        </button>
        <button
          type="button"
          onClick={() => onPageChange(page + 1)}
          disabled={!temProxima || carregando}
          className="inline-flex items-center gap-1 px-3 py-1.5 bg-white border border-slate-300 rounded-lg font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-40 disabled:cursor-not-allowed transition-colors cursor-pointer"
        >
          <span>Próxima</span>
          <ChevronRight className="w-3.5 h-3.5" />
        </button>
      </div>
    </div>
  );
}
