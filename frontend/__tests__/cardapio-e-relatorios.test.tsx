import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import CardapioSemanalPage, {
  converterParaItensLinha,
  converterParaItensLinhaSalada,
  extrairTextoRefeicao,
  limparQuantidadesParaRefeitorio,
  parseTextoParaItens,
} from "@/app/cardapio/page";
import RelatoriosPage from "@/app/(nutri)/relatorios/page";
import * as relatoriosApi from "@/lib/relatorios";
import * as cardapioApi from "@/lib/cardapio";
import { produtoService } from "@/lib/produtos";

const mockPush = vi.fn();
let mockAuthState = {
  autenticado: true,
  carregando: false,
  perfil: "NUTRICIONISTA" as "ADMIN" | "NUTRICIONISTA" | "COZINHA",
  usuario: {
    nome: "Raphaela Nutri",
    email: "nutri@ifpe.edu.br",
    perfil: "NUTRICIONISTA" as const,
  },
};

vi.mock("next/navigation", () => ({
  useRouter: () => ({
    push: mockPush,
    replace: vi.fn(),
  }),
  usePathname: () => "/cardapio",
}));

vi.mock("@/app/context/AuthContext", () => ({
  useAuth: () => mockAuthState,
}));

describe("Telas de Cardápio Semanal e Relatórios (#505)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: {
        nome: "Raphaela Nutri",
        email: "nutri@ifpe.edu.br",
        perfil: "NUTRICIONISTA",
      },
    };
  });

  it("converte e limpa textos e itens do Cardápio Semanal", () => {
    const itens = converterParaItensLinha({
      pratoPrincipal: "Frango Assado",
      acompanhamentos: "Arroz e Feijão",
      saladaSobremesa: "Alface",
      bebida: "Suco",
      insumosPlanejados: [
        { produtoId: "p1", nome: "Frango", unidadeMedida: "Kg", quantidadeTotal: 15 },
      ],
    });
    expect(itens.length).toBeGreaterThanOrEqual(4);
    expect(converterParaItensLinhaSalada({ itensSalada: [{ id: "1", nome: "Tomate" }] })).toHaveLength(1);
    expect(
      limparQuantidadesParaRefeitorio("- Cuscuz (10 kg) - Ovos 30 un")
    ).toBe("- Cuscuz - Ovos");

    const parsed = parseTextoParaItens("Salada: Alface + Tomate (2 kg)\n- Arroz (10 kg)");
    expect(parsed.itensSalada).toHaveLength(2);
    expect(parsed.itens).toHaveLength(1);
    expect(extrairTextoRefeicao({ itens: parsed.itens, itensSalada: parsed.itensSalada })).toContain("Salada:");
  });

  it("edita, valida duplicidade, salva e limpa a grade no CardapioSemanalPage", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 200 })
    );
    vi.spyOn(window, "confirm").mockReturnValue(true);

    render(<CardapioSemanalPage />);

    expect(screen.getByText("Cardápio Semanal")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /Editar Cardápio/i }));
    const textareas = screen.getAllByPlaceholderText(/Digite os itens do cardápio/i);

    // Tentar salvar com item duplicado na mesma refeição
    fireEvent.change(textareas[0], {
      target: { value: "- Cuscuz (10 kg)\n- Cuscuz (5 kg)" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));
    expect(screen.getByRole("alert")).toHaveTextContent(/Item duplicado/i);

    // Corrigir e salvar
    fireEvent.change(textareas[0], {
      target: { value: "- Cuscuz (10 kg)\n- Ovos mexidos (5 kg)" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));

    await waitFor(() => {
      expect(screen.getByText("Cardápio salvo com sucesso!")).toBeInTheDocument();
    });

    // Limpar Grade e navegar entre dias
    fireEvent.click(screen.getByRole("button", { name: /Editar Cardápio/i }));
    fireEvent.click(screen.getByRole("button", { name: /Limpar Grade/i }));
    const botoesTer = screen.queryAllByRole("button", { name: /Terça/i });
    if (botoesTer.length > 0) fireEvent.click(botoesTer[0]);
    const botoesHoje = screen.queryAllByRole("button", { name: /Hoje/i });
    if (botoesHoje.length > 0) fireEvent.click(botoesHoje[0]);
  });

  it("carrega KPIs, alterna períodos e exporta PDF e Excel no RelatoriosPage", async () => {
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockResolvedValue([
      {
        produtoId: "p1",
        produtoNome: "Carne Bovina",
        quantidadeEntradas: 40,
        quantidadeSaidas: 25,
        quantidadeProducaoInterna: 0,
        valorEntradas: 1200,
        saldoFinal: 15,
      },
      {
        produtoId: "p2",
        produtoNome: "Arroz Branco",
        quantidadeEntradas: 60,
        quantidadeSaidas: 30,
        quantidadeProducaoInterna: 0,
        valorEntradas: 300,
        saldoFinal: 30,
      },
    ]);
    vi.spyOn(relatoriosApi, "buscarGraficoConsumo").mockResolvedValue([
      { data: "2026-11-10", quantidade: 15 },
      { data: "2026-11-11", quantidade: 25 },
    ]);
    vi.spyOn(relatoriosApi, "exportarRelatorioPdf").mockResolvedValue();
    vi.spyOn(relatoriosApi, "exportarRelatorioExcel").mockResolvedValue();

    render(<RelatoriosPage />);

    await waitFor(() => {
      expect(screen.getByText("Relatórios & Indicadores")).toBeInTheDocument();
      expect(screen.getAllByText("Carne Bovina").length).toBeGreaterThan(0);
    });

    // Navegar entre meses, anos e modo personalizado
    fireEvent.click(screen.getByTitle("Mês anterior"));
    fireEvent.click(screen.getByTitle("Próximo mês"));
    fireEvent.click(screen.getByRole("button", { name: "Anual" }));
    fireEvent.click(screen.getByTitle("Ano anterior"));
    fireEvent.click(screen.getByTitle("Próximo ano"));
    const selectAno = screen.getByDisplayValue(/Ano 2026/i);
    fireEvent.change(selectAno, { target: { value: "2025" } });
    fireEvent.click(screen.getByRole("button", { name: "Personalizado" }));
    const dataInicio = document.getElementById("data-inicio") as HTMLInputElement | null;
    const dataFim = document.getElementById("data-fim") as HTMLInputElement | null;
    if (dataInicio && dataFim) {
      fireEvent.change(dataInicio, { target: { value: "2026-11-01" } });
      fireEvent.change(dataFim, { target: { value: "2026-11-30" } });
    }
    fireEvent.click(screen.getByRole("button", { name: "Mensal" }));

    // Interagir com barras/cards de categoria
    const barrasCategoria = document.querySelectorAll('[title*="% (R$"]');
    if (barrasCategoria.length > 0) {
      fireEvent.mouseEnter(barrasCategoria[0]);
      fireEvent.click(barrasCategoria[0]);
      fireEvent.mouseLeave(barrasCategoria[0]);
    }

    // Exportar PDF e Excel
    fireEvent.click(screen.getByTitle("Exportar relatório em PDF"));
    await waitFor(() => {
      expect(relatoriosApi.exportarRelatorioPdf).toHaveBeenCalled();
    });

    fireEvent.click(screen.getByTitle("Exportar relatório em Excel"));
    await waitFor(() => {
      expect(relatoriosApi.exportarRelatorioExcel).toHaveBeenCalled();
    });
  });

  it("lista, cadastra, edita e exclui cardápios cadastrados na aba Cardápios Cadastrados (#452)", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(null, { status: 204 })
    );
    vi.spyOn(produtoService, "listar").mockResolvedValue([
      {
        id: "prod-1",
        nome: "Arroz Parboilizado",
        categoria: "Grãos",
        unidadeMedida: "Kg",
        saldoTotal: 40,
      },
    ]);
    vi.spyOn(cardapioApi, "listarCardapios").mockResolvedValue([
      {
        id: "card-1",
        refeicao: "Almoço",
        data: "2026-11-30",
        pessoasEstimadas: 300,
        itens: [
          {
            id: "ic-1",
            produtoId: "prod-1",
            produtoNome: "Arroz Parboilizado",
            quantidadePorPessoa: 0.1,
            projecaoConsumo: 30,
          },
        ],
      },
    ]);
    vi.spyOn(cardapioApi, "cadastrarCardapio").mockResolvedValue({
      id: "card-2",
      refeicao: "Jantar",
      data: "2026-11-30",
      pessoasEstimadas: 150,
      itens: [
        {
          id: "ic-2",
          produtoId: "prod-1",
          produtoNome: "Arroz Parboilizado",
          quantidadePorPessoa: 0.1,
          projecaoConsumo: 15,
        },
      ],
    });
    vi.spyOn(cardapioApi, "editarCardapio").mockResolvedValue({
      id: "card-1",
      refeicao: "Almoço Especial",
      data: "2026-11-30",
      pessoasEstimadas: 350,
      itens: [
        {
          id: "ic-1",
          produtoId: "prod-1",
          produtoNome: "Arroz Parboilizado",
          quantidadePorPessoa: 0.1,
          projecaoConsumo: 35,
        },
      ],
    });
    vi.spyOn(cardapioApi, "excluirCardapio").mockResolvedValue();

    render(<CardapioSemanalPage />);

    fireEvent.click(screen.getByRole("button", { name: /Cardápios Cadastrados/i }));

    await waitFor(() => {
      expect(screen.getByText("Almoço")).toBeInTheDocument();
      expect(screen.getByText("Arroz Parboilizado")).toBeInTheDocument();
    });

    // Cadastrar novo cardápio (adicionando e removendo linha de insumo)
    fireEvent.click(screen.getByRole("button", { name: /Novo Cardápio/i }));
    fireEvent.click(screen.getByRole("button", { name: /\+ Adicionar Insumo/i }));
    const botoesRemoverInsumo = screen.getAllByTitle("Remover insumo");
    fireEvent.click(botoesRemoverInsumo[1]);
    fireEvent.change(screen.getByPlaceholderText("Ex: Almoço"), {
      target: { value: "Jantar" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Cardápio/i }));

    await waitFor(() => {
      expect(cardapioApi.cadastrarCardapio).toHaveBeenCalled();
      expect(screen.getByText("Jantar")).toBeInTheDocument();
    });

    // Editar cardápio existente
    const botoesEditar = screen.getAllByTitle("Editar cardápio");
    fireEvent.click(botoesEditar[1]);
    fireEvent.change(screen.getByPlaceholderText("Ex: Almoço"), {
      target: { value: "Almoço Especial" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Cardápio/i }));

    await waitFor(() => {
      expect(cardapioApi.editarCardapio).toHaveBeenCalledWith(
        "card-1",
        expect.objectContaining({ refeicao: "Almoço Especial" })
      );
      expect(screen.getByText("Almoço Especial")).toBeInTheDocument();
    });

    // Excluir cardápio
    const botoesExcluir = screen.getAllByTitle("Excluir cardápio");
    fireEvent.click(botoesExcluir[0]);
    expect(
      screen.getByRole("heading", { name: "Confirmar Exclusão" })
    ).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Confirmar Exclusão/i }));

    await waitFor(() => {
      expect(cardapioApi.excluirCardapio).toHaveBeenCalledWith("card-2");
    });
  });
});
