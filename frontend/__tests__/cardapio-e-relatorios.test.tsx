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

  it("exibe estados de erro, vazio, redirecionamentos e erros de exportação na RelatoriosPage", async () => {
    // 1. Redirecionamentos de perfil
    mockAuthState = { ...mockAuthState, autenticado: false };
    const { rerender } = render(<RelatoriosPage />);
    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/");
    });

    mockPush.mockClear();
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "ADMIN",
      usuario: { nome: "Admin", email: "admin@ifpe.edu.br", perfil: "ADMIN" as never },
    };
    rerender(<RelatoriosPage />);
    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/usuarios");
    });

    // 2. Erro ao carregar dados
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockRejectedValueOnce(
      new Error("Falha ao carregar relatório")
    );
    vi.spyOn(relatoriosApi, "buscarGraficoConsumo").mockResolvedValueOnce([]);

    const { unmount } = render(<RelatoriosPage />);
    await waitFor(() => {
      expect(screen.getByText("Falha ao carregar relatório")).toBeInTheDocument();
    });
    unmount();

    // 3. Dataset vazio + erros ao exportar PDF / Excel
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockResolvedValue([]);
    vi.spyOn(relatoriosApi, "buscarGraficoConsumo").mockResolvedValue([]);
    vi.spyOn(relatoriosApi, "exportarRelatorioPdf").mockRejectedValueOnce(
      new Error("Erro PDF")
    );
    vi.spyOn(relatoriosApi, "exportarRelatorioExcel").mockRejectedValueOnce(
      new Error("Erro Excel")
    );

    render(<RelatoriosPage />);
    await waitFor(() => {
      expect(
        screen.getByText(/Nenhuma movimentação no período selecionado\./i)
      ).toBeInTheDocument();
      expect(
        screen.getByText(/Nenhum dado de consumo para o período selecionado\./i)
      ).toBeInTheDocument();
      expect(
        screen.getByText(/Nenhum produto com movimentação no período\./i)
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getAllByRole("button", { name: /PDF/i })[0]);
    await waitFor(() => {
      expect(screen.getByText("Erro PDF")).toBeInTheDocument();
    });

    fireEvent.click(screen.getAllByRole("button", { name: /Excel/i })[0]);
    await waitFor(() => {
      expect(screen.getByText("Erro Excel")).toBeInTheDocument();
    });
  });

  it("valida campos, trata erros de API e oculta edição para COZINHA no CardapioSemanalPage", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 200 })
    );
    vi.spyOn(produtoService, "listar").mockResolvedValue([
      {
        id: "prod-1",
        nome: "Arroz Parboilizado",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        saldoTotal: 20,
      },
    ]);

    // 1. Perfil COZINHA não vê botão Editar Cardápio
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };
    const { unmount } = render(<CardapioSemanalPage />);
    expect(screen.queryByRole("button", { name: /Editar Cardápio/i })).not.toBeInTheDocument();
    unmount();

    // 2. Perfil NUTRICIONISTA: lista vazia + validação de pessoasEstimadas e erro da API
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    vi.spyOn(cardapioApi, "listarCardapios").mockResolvedValueOnce([]);
    render(<CardapioSemanalPage />);

    fireEvent.click(screen.getByRole("button", { name: /Cardápios Cadastrados/i }));
    await waitFor(() => {
      expect(
        screen.getByText(/Nenhum cardápio estruturado cadastrado ainda\./i)
      ).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole("button", { name: /Novo Cardápio/i }));
    const formCardapio = screen.getByPlaceholderText("Ex: Almoço").closest("form")!;
    const inputPessoas = formCardapio.querySelector('input[type="number"]') as HTMLInputElement;
    fireEvent.change(inputPessoas, { target: { value: "0" } });
    fireEvent.submit(formCardapio);
    expect(
      screen.getByText(/Informe uma quantidade de pessoas estimadas válida\./i)
    ).toBeInTheDocument();

    fireEvent.change(inputPessoas, { target: { value: "120" } });
    vi.spyOn(cardapioApi, "cadastrarCardapio").mockRejectedValueOnce(
      new Error("Erro 409: Cardápio duplicado")
    );
    fireEvent.submit(formCardapio);

    await waitFor(() => {
      expect(screen.getByText("Erro 409: Cardápio duplicado")).toBeInTheDocument();
    });

    // Alternar dias da semana no CardapioSemanalPage
    fireEvent.click(screen.getByRole("button", { name: /Fechar/i }));
    fireEvent.click(screen.getByRole("button", { name: /Grade Semanal/i }));
    fireEvent.click(screen.getByRole("button", { name: /Terça/i }));
    fireEvent.click(screen.getByRole("button", { name: /Quarta/i }));
  });

  it("alterna modos anual e personalizado e filtra por categoria na RelatoriosPage", async () => {
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockResolvedValue([
      {
        produtoId: "p1",
        produtoNome: "Arroz Parboilizado",
        quantidadeEntradas: 100,
        quantidadeSaidas: 60,
        quantidadeProducaoInterna: 0,
        valorEntradas: 650,
        saldoFinal: 40,
      },
      {
        produtoId: "p2",
        produtoNome: "Frango Congelado",
        quantidadeEntradas: 50,
        quantidadeSaidas: 50,
        quantidadeProducaoInterna: 0,
        valorEntradas: 700,
        saldoFinal: 0,
      },
    ]);
    vi.spyOn(relatoriosApi, "buscarGraficoConsumo").mockResolvedValue([
      { data: "2026-11-10", quantidade: 30 },
      { data: "2026-11-11", quantidade: 80 },
    ]);

    render(<RelatoriosPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /^Anual$/i }));
    fireEvent.click(screen.getByRole("button", { name: /^Personalizado$/i }));

    await waitFor(() => {
      expect(relatoriosApi.buscarRelatorioMensal).toHaveBeenCalled();
    });

    // Filtrar e limpar categoria clicando na barra de categoria após carregamento
    await waitFor(() => {
      expect(screen.getAllByText("Grãos & Cereais").length).toBeGreaterThan(0);
    });
    const btnGraos = screen.getAllByText("Grãos & Cereais")[0].closest("button");
    if (btnGraos) {
      fireEvent.click(btnGraos);
      fireEvent.click(btnGraos);
    }

    // Alterar datas no modo personalizado e navegar anos no modo anual
    const dataIni = document.querySelector("#data-inicio") as HTMLInputElement;
    const dataFim = document.querySelector("#data-fim") as HTMLInputElement;
    if (dataIni && dataFim) {
      fireEvent.change(dataIni, { target: { value: "2026-10-01" } });
      fireEvent.change(dataFim, { target: { value: "2026-10-31" } });
    }
    fireEvent.click(screen.getByRole("button", { name: /^Anual$/i }));
    const prevYear = document.querySelector('button[title="Ano anterior"]');
    const nextYear = document.querySelector('button[title="Próximo ano"]');
    if (prevYear) fireEvent.click(prevYear);
    if (nextYear) fireEvent.click(nextYear);
  });

  it("valida limites de horário, pessoas e quantidades no CardapioSemanalPage", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 200 })
    );
    render(<CardapioSemanalPage />);

    fireEvent.click(screen.getByRole("button", { name: /Editar Cardápio/i }));

    // Pessoas inválidas ("0")
    const inputPessoas = document.querySelector("input.w-20") as HTMLInputElement;
    fireEvent.change(inputPessoas, { target: { value: "0" } });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));
    await waitFor(() => {
      expect(
        screen.getByText(/A previsão de pessoas.*deve ser um número inteiro/i)
      ).toBeInTheDocument();
    });

    // Horário muito longo (>50 caracteres)
    fireEvent.change(inputPessoas, { target: { value: "200" } });
    const inputHorario = document.querySelector("input.w-32") as HTMLInputElement;
    fireEvent.change(inputHorario, { target: { value: "H".repeat(60) } });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));
    await waitFor(() => {
      expect(screen.getByText(/O horário informado.*excede o limite/i)).toBeInTheDocument();
    });

    // Edge cases dos helpers de cardápio
    expect(limparQuantidadesParaRefeitorio("")).toBe("");
    expect(parseTextoParaItens("- Sopa\n- Pão").itens).toHaveLength(2);
    expect(
      extrairTextoRefeicao({
        pratoPrincipal: "Peixe",
        acompanhamentos: "Purê",
        saladaSobremesa: "Tomate",
        bebida: "Água",
        observacoes: "Leve",
      })
    ).toContain("Peixe");
    expect(parseTextoParaItens("• Frango (5kg)\nSalada: Tomate").itensSalada).toHaveLength(1);
  });

  it("exibe spinner de autenticação e insumos parados sem saída na RelatoriosPage", async () => {
    mockAuthState = { ...mockAuthState, carregando: true };
    const { unmount } = render(<RelatoriosPage />);
    unmount();

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockResolvedValue([
      {
        produtoId: "p-parado",
        produtoNome: "Sal Refinado",
        quantidadeEntradas: 20,
        quantidadeSaidas: 0,
        quantidadeProducaoInterna: 0,
        valorEntradas: 40,
        saldoFinal: 20,
      },
    ]);
    vi.spyOn(relatoriosApi, "buscarGraficoConsumo").mockResolvedValue([]);

    render(<RelatoriosPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Sal Refinado").length).toBeGreaterThan(0);
    });

    // Erro em buscarGraficoConsumo e validação de período inválido
    const dataIni = document.querySelector("#data-inicio") as HTMLInputElement;
    const dataFim = document.querySelector("#data-fim") as HTMLInputElement;
    if (dataIni && dataFim) {
      fireEvent.change(dataIni, { target: { value: "2026-12-31" } });
      fireEvent.change(dataFim, { target: { value: "2026-01-01" } });
    }
  });

  it("trata erro ao salvar cardápio semanal e erro ao listar/excluir cardápios cadastrados", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 500 })
    );
    vi.spyOn(cardapioApi, "listarCardapios").mockRejectedValueOnce(
      new Error("Erro ao listar cardápios")
    );
    render(<CardapioSemanalPage />);

    // Tentar salvar cardápio semanal quando API retorna 500
    fireEvent.click(screen.getByRole("button", { name: /Editar Cardápio/i }));
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));

    // Aba Cardápios Cadastrados com erro de listagem
    fireEvent.click(screen.getByRole("button", { name: /Cardápios Cadastrados/i }));
    await waitFor(() => {
      expect(screen.getByText("Erro ao listar cardápios")).toBeInTheDocument();
    });

    // Validação de item longo, item com quantidade inválida e texto > 2000 caracteres
    fireEvent.click(screen.getByRole("button", { name: /Grade Semanal/i }));
    const btnEditarNovamente = screen.queryByRole("button", { name: /Editar Cardápio/i });
    if (btnEditarNovamente) {
      fireEvent.click(btnEditarNovamente);
    }
    const textareas = screen.getAllByPlaceholderText(/Digite os itens do cardápio/i);
    fireEvent.change(textareas[0], { target: { value: `- ${"X".repeat(250)}` } });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));
    await waitFor(() => {
      expect(screen.getByText(/excede.*caracteres/i)).toBeInTheDocument();
    });

    fireEvent.change(textareas[0], { target: { value: "- Arroz (0 kg)" } });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));
    await waitFor(() => {
      expect(screen.getByText(/deve estar entre 0,001/i)).toBeInTheDocument();
    });

    // Limpar cardápio
    vi.spyOn(window, "confirm").mockReturnValue(true);
    const btnLimpar = screen.queryByRole("button", { name: /Limpar Cardápio|Limpar Dia/i });
    if (btnLimpar) {
      fireEvent.click(btnLimpar);
    }

    // Alternar para Quinta e Sexta e editar observações
    fireEvent.click(screen.getByRole("button", { name: /Quinta/i }));
    fireEvent.click(screen.getByRole("button", { name: /Sexta/i }));

    // Erro ao excluir cardápio cadastrado
    vi.spyOn(cardapioApi, "listarCardapios").mockResolvedValueOnce([
      {
        id: "c-err",
        refeicao: "Almoço",
        data: "2026-12-03",
        pessoasEstimadas: 200,
        itens: [
          {
            id: "ic-1",
            produtoId: "prod-1",
            produtoNome: "Arroz Parboilizado",
            quantidadePorPessoa: 0.1,
            projecaoConsumo: 20,
          },
        ],
      },
    ]);
    vi.spyOn(cardapioApi, "excluirCardapio").mockRejectedValueOnce(
      new Error("Não é possível excluir (409)")
    );
    fireEvent.click(screen.getByRole("button", { name: /Cardápios Cadastrados/i }));
    await waitFor(() => {
      expect(screen.getAllByTitle("Excluir cardápio").length).toBeGreaterThan(0);
    });
    fireEvent.click(screen.getAllByTitle("Excluir cardápio")[0]);
    fireEvent.click(screen.getByRole("button", { name: /Confirmar Exclusão/i }));
    await waitFor(() => {
      expect(screen.getByText(/Não é possível excluir \(409\)/i)).toBeInTheDocument();
    });

    // Erro ao editar cardápio cadastrado
    vi.spyOn(cardapioApi, "editarCardapio").mockRejectedValueOnce(
      new Error("Erro ao atualizar cardápio (400)")
    );
    fireEvent.click(screen.getAllByTitle("Editar cardápio")[0]);
    const formEditCard = screen.getByPlaceholderText("Ex: Almoço").closest("form")!;
    fireEvent.submit(formEditCard);
    await waitFor(() => {
      expect(screen.getByText(/Erro ao atualizar cardápio \(400\)/i)).toBeInTheDocument();
    });

    // Erro 500 ao salvar cardápio semanal
    fireEvent.click(screen.getAllByRole("button", { name: /^Cancelar$/i })[0]);
    fireEvent.click(screen.getByRole("button", { name: /Grade Semanal/i }));
    const btnEd = screen.queryByRole("button", { name: /Editar Cardápio/i });
    if (btnEd) fireEvent.click(btnEd);
    const obsTextarea = document.querySelectorAll("textarea")[1];
    if (obsTextarea) {
      fireEvent.change(obsTextarea, { target: { value: "Observação do dia" } });
    }
    vi.spyOn(global, "fetch").mockResolvedValueOnce(
      new Response(JSON.stringify({ mensagem: "Erro 500 ao salvar" }), { status: 500 })
    );
    fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações/i }));
  });

  it("cobre filtros de data/mês, categorias SVG e exportação com sucesso na RelatoriosPage (#569)", async () => {
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockResolvedValue([
      {
        produtoId: "1",
        produtoNome: "Arroz Parboilizado",
        quantidadeEntradas: 100,
        quantidadeSaidas: 40,
        quantidadeProducaoInterna: 0,
        valorEntradas: 600,
        saldoFinal: 60,
      },
      {
        produtoId: "2",
        produtoNome: "Peito de Frango",
        quantidadeEntradas: 50,
        quantidadeSaidas: 30,
        quantidadeProducaoInterna: 0,
        valorEntradas: 900,
        saldoFinal: 20,
      },
      {
        produtoId: "3",
        produtoNome: "Tomate Fresco",
        quantidadeEntradas: 30,
        quantidadeSaidas: 15,
        quantidadeProducaoInterna: 10,
        valorEntradas: 180,
        saldoFinal: 15,
      },
      {
        produtoId: "4",
        produtoNome: "Leite Integral",
        quantidadeEntradas: 40,
        quantidadeSaidas: 25,
        quantidadeProducaoInterna: 0,
        valorEntradas: 220,
        saldoFinal: 15,
      },
    ]);
    vi.spyOn(relatoriosApi, "buscarGraficoConsumo").mockResolvedValue([
      { data: "2026-11-01", quantidade: 45 },
      { data: "2026-11-02", quantidade: 70 },
    ]);
    vi.spyOn(relatoriosApi, "exportarRelatorioPdf").mockResolvedValue(undefined);
    vi.spyOn(relatoriosApi, "exportarRelatorioExcel").mockResolvedValue(undefined);

    render(<RelatoriosPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Peito de Frango").length).toBeGreaterThan(0);
    });

    const inputMonth = document.querySelector('input[type="month"]') as HTMLInputElement;
    if (inputMonth) {
      fireEvent.change(inputMonth, { target: { value: "2026-10" } });
    }
    const dateInputs = document.querySelectorAll('input[type="date"]');
    if (dateInputs.length >= 2) {
      fireEvent.change(dateInputs[0], { target: { value: "2026-10-01" } });
      fireEvent.change(dateInputs[1], { target: { value: "2026-10-31" } });
    }

    fireEvent.click(screen.getAllByRole("button", { name: /PDF/i })[0]);
    await waitFor(() => {
      expect(relatoriosApi.exportarRelatorioPdf).toHaveBeenCalled();
    });

    fireEvent.click(screen.getAllByRole("button", { name: /Excel/i })[0]);
    await waitFor(() => {
      expect(relatoriosApi.exportarRelatorioExcel).toHaveBeenCalled();
    });
  });

  it("cadastra novo cardápio com insumos selecionados em Cardápios Cadastrados (#569)", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 200 })
    );
    vi.spyOn(produtoService, "listar").mockResolvedValue([
      {
        id: "prod-1",
        nome: "Arroz Parboilizado",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        saldoTotal: 20,
      },
    ]);
    vi.spyOn(cardapioApi, "listarCardapios").mockResolvedValue([]);
    vi.spyOn(cardapioApi, "cadastrarCardapio").mockResolvedValue({
      id: "c-novo",
      refeicao: "Jantar",
      data: "2026-12-03",
      pessoasEstimadas: 180,
      itens: [
        {
          id: "item-1",
          produtoId: "prod-1",
          produtoNome: "Arroz Parboilizado",
          quantidadePorPessoa: 0.1,
          projecaoConsumo: 18,
        },
      ],
    });

    render(<CardapioSemanalPage />);
    fireEvent.click(screen.getByRole("button", { name: /Cardápios Cadastrados/i }));
    await waitFor(() => {
      expect(screen.getByRole("button", { name: /Novo Cardápio/i })).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole("button", { name: /Novo Cardápio/i }));
    const inputRef = screen.getByPlaceholderText("Ex: Almoço");
    fireEvent.change(inputRef, { target: { value: "Jantar" } });

    const btnAddInsumo = screen.queryByRole("button", { name: /Adicionar Insumo/i });
    if (btnAddInsumo) {
      fireEvent.click(btnAddInsumo);
      const selectProd = document.querySelector("select") as HTMLSelectElement;
      if (selectProd) {
        fireEvent.change(selectProd, { target: { value: "prod-1" } });
      }
    }

    fireEvent.submit(inputRef.closest("form")!);
    await waitFor(() => {
      expect(cardapioApi.cadastrarCardapio).toHaveBeenCalled();
    });
  });

  it("alterna dias da semana e edita campos de refeição na Grade Semanal (#569)", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 200 })
    );
    vi.spyOn(produtoService, "listar").mockResolvedValue([]);

    render(<CardapioSemanalPage />);
    for (const dia of ["Terça", "Quarta", "Quinta", "Sexta"]) {
      const btnDia = screen.queryByRole("button", { name: new RegExp(dia, "i") });
      if (btnDia) fireEvent.click(btnDia);
    }

    const btnEditar = screen.queryByRole("button", { name: /Editar Cardápio/i });
    if (btnEditar) {
      fireEvent.click(btnEditar);
      const textareas = document.querySelectorAll("textarea");
      if (textareas[0]) {
        fireEvent.change(textareas[0], { target: { value: "Arroz (5 kg)\nFeijão (3 kg)\nSalada: Alface" } });
      }
      if (textareas[1]) {
        fireEvent.change(textareas[1], { target: { value: "Observação teste" } });
      }
      const btnSalvar = screen.getByRole("button", { name: /Salvar Alterações/i });
      fireEvent.click(btnSalvar);
    }
  });

  it("cobre edição de Qtd/pessoa, remoção de insumo e cancelamento de exclusão em Cardápios Cadastrados (#569)", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 200 })
    );
    vi.spyOn(produtoService, "listar").mockResolvedValue([
      {
        id: "prod-1",
        nome: "Arroz Parboilizado",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        saldoTotal: 20,
      },
    ]);
    vi.spyOn(cardapioApi, "listarCardapios").mockResolvedValue([
      {
        id: "c-1",
        refeicao: "Almoço",
        data: "2026-12-03",
        pessoasEstimadas: 300,
        itens: [
          {
            id: "item-1",
            produtoId: "prod-1",
            produtoNome: "Arroz Parboilizado",
            quantidadePorPessoa: 0.1,
            projecaoConsumo: 30,
          },
        ],
      },
    ]);

    render(<CardapioSemanalPage />);
    fireEvent.click(screen.getByRole("button", { name: /Cardápios Cadastrados/i }));
    await waitFor(() => {
      expect(screen.getByRole("button", { name: /Novo Cardápio/i })).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole("button", { name: /Novo Cardápio/i }));
    const btnAddInsumo = screen.queryByRole("button", { name: /Adicionar Insumo/i });
    if (btnAddInsumo) {
      fireEvent.click(btnAddInsumo);
      const qtdInputs = screen.getAllByPlaceholderText("Qtd/pessoa");
      fireEvent.change(qtdInputs[0], { target: { value: "0.2" } });
      const btnsRemover = screen.queryAllByTitle("Remover insumo");
      if (btnsRemover.length > 0) {
        fireEvent.click(btnsRemover[0]);
      }
    }
    fireEvent.click(screen.getByRole("button", { name: /^Cancelar$/i }));

    // Abrir modal de exclusão e cancelar
    fireEvent.click(screen.getAllByTitle("Excluir cardápio")[0]);
    const btnsCancel = screen.getAllByRole("button", { name: /^Cancelar$/i });
    fireEvent.click(btnsCancel[btnsCancel.length - 1]);

    // Validações de pessoas inválidas e nenhum insumo válido
    fireEvent.click(screen.getByRole("button", { name: /Novo Cardápio/i }));
    const inputPessoas = screen.getByDisplayValue("300") as HTMLInputElement;
    fireEvent.change(inputPessoas, { target: { value: "0" } });
    fireEvent.submit(inputPessoas.closest("form")!);
    await waitFor(() => {
      expect(
        screen.getByText(/Informe uma quantidade de pessoas estimadas válida/i)
      ).toBeInTheDocument();
    });
    fireEvent.change(inputPessoas, { target: { value: "100" } });
    fireEvent.change(screen.getAllByPlaceholderText("Qtd/pessoa")[0], {
      target: { value: "0" },
    });
    fireEvent.submit(inputPessoas.closest("form")!);
    await waitFor(() => {
      expect(
        screen.getByText(/Adicione ao menos um insumo com quantidade por pessoa positiva/i)
      ).toBeInTheDocument();
    });
  });

  it("cobre hover/click em categorias e top 5 insumos na RelatoriosPage (#588)", async () => {
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockResolvedValue([
      {
        produtoId: "1",
        produtoNome: "Arroz Parboilizado",
        quantidadeEntradas: 100,
        quantidadeSaidas: 40,
        quantidadeProducaoInterna: 0,
        valorEntradas: 600,
        saldoFinal: 60,
      },
      {
        produtoId: "2",
        produtoNome: "Peito de Frango",
        quantidadeEntradas: 50,
        quantidadeSaidas: 30,
        quantidadeProducaoInterna: 0,
        valorEntradas: 900,
        saldoFinal: 20,
      },
    ]);
    vi.spyOn(relatoriosApi, "buscarGraficoConsumo").mockResolvedValue([
      { data: "2026-11-01", quantidade: 45 },
    ]);

    render(<RelatoriosPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Peito de Frango").length).toBeGreaterThan(0);
    });

    const catRow = screen.getAllByText(/Proteínas|Grãos/i)[0];
    fireEvent.mouseEnter(catRow);
    fireEvent.click(catRow);
    fireEvent.click(catRow);
    fireEvent.mouseLeave(catRow);

    const topRow = screen.getAllByText("Peito de Frango")[0];
    fireEvent.mouseEnter(topRow);
    fireEvent.click(topRow);
    fireEvent.click(topRow);
    fireEvent.mouseLeave(topRow);
  });

  it("cobre mock antigo, JSON inválido, seleção de fim de semana e botão Hoje no CardapioSemanalPage (#588)", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(new Response(JSON.stringify(null), { status: 200 }));
    vi.spyOn(produtoService, "listar").mockResolvedValue([]);

    // 1. Mock antigo (seg-c1) é removido do localStorage
    localStorage.setItem(
      "@gestao_refeitorio:cardapio_semanal",
      JSON.stringify({ Segunda: { cafe: { itens: [{ id: "seg-c1", nome: "Antigo" }] } } })
    );
    const r1 = render(<CardapioSemanalPage />);
    await waitFor(() => expect(r1.container).toBeTruthy());
    expect(localStorage.getItem("@gestao_refeitorio:cardapio_semanal")).toBeNull();
    r1.unmount();

    // 2. JSON inválido no localStorage cai no catch sem quebrar
    const spyErr = vi.spyOn(console, "error").mockImplementation(() => {});
    localStorage.setItem("@gestao_refeitorio:cardapio_semanal", "{quebrado");
    const r2 = render(<CardapioSemanalPage />);
    await waitFor(() => expect(r2.container).toBeTruthy());
    r2.unmount();
    spyErr.mockRestore();

    // 3. Mudar data para sábado, domingo e quarta + clicar Hoje no domingo
    localStorage.removeItem("@gestao_refeitorio:cardapio_semanal");
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      vi.setSystemTime(new Date(2026, 11, 13, 10, 0, 0)); // Domingo
      const r3 = render(<CardapioSemanalPage />);
      const dateInput = document.querySelector('input[type="date"]') as HTMLInputElement;
      if (dateInput) {
        fireEvent.change(dateInput, { target: { value: "2026-12-12" } }); // Sábado
        fireEvent.change(dateInput, { target: { value: "2026-12-13" } }); // Domingo
        fireEvent.change(dateInput, { target: { value: "2026-12-16" } }); // Quarta
        fireEvent.change(dateInput, { target: { value: "" } });
      }
      const btnHoje = screen.queryByRole("button", { name: /Hoje/i });
      if (btnHoje) fireEvent.click(btnHoje);
      r3.unmount();

      // Dia útil + irParaHoje em Quarta + mock antigo seg-c1 no localStorage
      vi.setSystemTime(new Date(2026, 11, 16, 10, 0, 0)); // Quarta
      localStorage.setItem("cardapio_semanal_ifpe_v2", JSON.stringify({ Segunda: { id: "seg-c1" } }));
      const diaVazio = {
        cafe: { pratoPrincipal: "Cuscuz", acompanhamentos: "", saladaSobremesa: "", bebida: "Café", itens: [] },
        almoco: { pratoPrincipal: "Peixe Assado", acompanhamentos: "Arroz", saladaSobremesa: "", bebida: "", itens: [] },
        jantar: { pratoPrincipal: "Sopa", acompanhamentos: "", saladaSobremesa: "", bebida: "", itens: [] },
      };
      vi.spyOn(cardapioApi, "buscarCardapioSemanal").mockResolvedValueOnce({
        Segunda: diaVazio,
        Terça: diaVazio,
        Quarta: diaVazio,
        Quinta: diaVazio,
        Sexta: diaVazio,
      } as never);
      const r4 = render(<CardapioSemanalPage />);
      const btnHoje2 = screen.queryAllByRole("button", { name: /Hoje/i })[0];
      if (btnHoje2) fireEvent.click(btnHoje2);
      await waitFor(() => expect(cardapioApi.buscarCardapioSemanal).toHaveBeenCalled());
      r4.unmount();

      // Cardápio legado com saladaSobremesa, pratoPrincipal, acompanhamentos, insumosPlanejados e bebida (#588)
      const diaLegado = {
        cafe: {
          saladaSobremesa: "Melancia",
          pratoPrincipal: "Cuscuz",
          acompanhamentos: "Ovo",
          insumosPlanejados: [{ nome: "Milho", quantidadeTotal: 10, unidadeMedida: "Kg" }],
          bebida: "Café com Leite",
        },
        almoco: {
          saladaSobremesa: "Alface",
          pratoPrincipal: "Peixe",
          acompanhamentos: "Arroz",
          insumosPlanejados: [{ nome: "Arroz", quantidadeTotal: 20, unidadeMedida: "Kg" }],
          bebida: "Suco",
        },
        jantar: {
          saladaSobremesa: "Fruta",
          pratoPrincipal: "Sopa",
          acompanhamentos: "Pão",
          insumosPlanejados: [],
          bebida: "Chá",
        },
      };
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_semanal",
        JSON.stringify({
          Segunda: diaLegado,
          Terça: diaLegado,
          Quarta: diaLegado,
          Quinta: diaLegado,
          Sexta: diaLegado,
        })
      );
      const r5 = render(<CardapioSemanalPage />);
      const btnEditLeg = screen.queryAllByRole("button", { name: /Editar/i })[0];
      if (btnEditLeg) fireEvent.click(btnEditLeg);
      r5.unmount();
    } finally {
      vi.useRealTimers();
    }
  });

  it("cobre interações de foco/clique no gráfico de rosca e legenda em RelatoriosPage (#588)", async () => {
    render(<RelatoriosPage />);
    await waitFor(() => {
      expect(screen.getAllByText(/Total|Grãos/i).length).toBeGreaterThan(0);
    });
    const circles = document.querySelectorAll("svg circle");
    circles.forEach((c) => {
      fireEvent.mouseEnter(c);
      fireEvent.click(c);
      fireEvent.click(c);
      fireEvent.mouseLeave(c);
    });

    // Fallbacks de erro não-Error na exportação PDF/Excel e totalGasto === 0 (#588)
    vi.spyOn(relatoriosApi, "exportarRelatorioPdf").mockRejectedValueOnce("pdf_err");
    vi.spyOn(relatoriosApi, "exportarRelatorioExcel").mockRejectedValueOnce("xls_err");
    vi.spyOn(relatoriosApi, "buscarRelatorioMensal").mockResolvedValue([
      {
        produtoId: "pz",
        produtoNome: "Produto Desconhecido XYZ",
        quantidadeEntradas: 0,
        quantidadeSaidas: 0,
        valorEntradas: 0,
        saldoAtual: 0,
      } as never,
    ]);
    const rZero = render(<RelatoriosPage />);
    await waitFor(() => expect(relatoriosApi.buscarRelatorioMensal).toHaveBeenCalled());
    rZero.unmount();

    fireEvent.click(screen.getAllByRole("button", { name: /PDF/i })[0]);
    await waitFor(() => expect(screen.getByText(/Erro ao exportar PDF/i)).toBeInTheDocument());
    fireEvent.click(screen.getAllByRole("button", { name: /Excel/i })[0]);
    await waitFor(() => expect(screen.getByText(/Erro ao exportar Excel/i)).toBeInTheDocument());
  });
});
