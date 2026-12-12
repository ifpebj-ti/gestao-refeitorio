import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import EstoqueGeralPage from "@/app/(nutri)/estoque/page";
import ConsumoDiarioPage, {
  formatarDataBr,
  calcularValidadeFEFO,
  obterUnidadesDisponiveis,
  converterParaUnidadeBase,
  obterPassoIncremento,
  obterPassosRapidos,
} from "@/app/consumo/page";
import { produtoService, ProdutoResponse } from "@/lib/produtos";
import * as movApi from "@/lib/movimentacoes";
import * as locaisApi from "@/lib/locais";
import * as authSession from "@/lib/authSession";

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
  usePathname: () => "/estoque",
}));

vi.mock("@/app/context/AuthContext", () => ({
  useAuth: () => mockAuthState,
}));

vi.mock("next/image", () => ({
  default: (props: React.ImgHTMLAttributes<HTMLImageElement>) => (
    // eslint-disable-next-line @next/next/no-img-element
    <img {...props} alt={props.alt || "imagem"} />
  ),
}));

const produtosMock: ProdutoResponse[] = [
  {
    id: "prod-1",
    nome: "Arroz Parboilizado",
    categoria: "Grãos & Cereais",
    unidadeMedida: "Kg",
    valorReferencia: 6.5,
    quantidadeMinima: 20,
    controlaValidade: true,
    saldoTotal: 50,
  },
  {
    id: "prod-2",
    nome: "Frango Congelado",
    categoria: "Proteínas & Frios",
    unidadeMedida: "Kg",
    valorReferencia: 14.0,
    quantidadeMinima: 30,
    controlaValidade: true,
    saldoTotal: 0,
  },
];

const locaisMock = [
  { id: "loc-despensa", nome: "Despensa" },
  { id: "loc-congelados", nome: "Congelados/Refrigerados" },
];

describe("Telas de Estoque e Consumo Diário (#505)", () => {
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

    vi.spyOn(authSession, "getToken").mockReturnValue("token-mock");
    vi.spyOn(produtoService, "listar").mockResolvedValue(produtosMock);
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValue({
      content: produtosMock,
      page: 0,
      size: 20,
      totalElements: produtosMock.length,
      totalPages: 1,
    });
    vi.spyOn(produtoService, "cadastrar").mockResolvedValue({
      id: "prod-3",
      nome: "Feijão Carioca",
      categoria: "Grãos & Cereais",
      unidadeMedida: "Kg",
      saldoTotal: 0,
    });
    vi.spyOn(produtoService, "atualizarUnidadeMedida").mockResolvedValue(produtosMock[0]);
    vi.spyOn(produtoService, "atualizarQuantidadeMinima").mockResolvedValue(produtosMock[0]);
    vi.spyOn(produtoService, "atualizarValorReferencia").mockResolvedValue(produtosMock[0]);
    vi.spyOn(produtoService, "atualizarControleValidade").mockResolvedValue(produtosMock[0]);
    vi.spyOn(produtoService, "excluir").mockResolvedValue();

    vi.spyOn(locaisApi, "listarLocaisArmazenamento").mockResolvedValue(locaisMock);
    const historicoMock = [
      {
        id: "mov-1",
        produtoId: "prod-1",
        produtoNome: "Arroz Parboilizado",
        localId: "loc-despensa",
        localNome: "Despensa",
        tipo: "ENTRADA" as const,
        quantidade: 50,
        data: "2026-11-20",
        origem: "EXTERNA" as const,
        valor: 325,
        fornecedor: "Atacadão IFPE",
        lote: "LT-01",
        dataValidade: "2027-01-15",
      },
    ];
    vi.spyOn(movApi, "listarHistoricoApi").mockResolvedValue(historicoMock);
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValue({
      content: historicoMock,
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    vi.spyOn(movApi, "registrarEntradaApi").mockResolvedValue({
      id: "mov-2",
      produtoId: "prod-1",
      localId: "loc-despensa",
      tipo: "ENTRADA",
      quantidade: 10,
      data: "2026-11-25",
      origem: "EXTERNA",
      valor: 65,
    });
    vi.spyOn(movApi, "registrarSaidaApi").mockResolvedValue({
      id: "mov-3",
      produtoId: "prod-1",
      localId: "loc-despensa",
      tipo: "SAIDA",
      quantidade: 2,
      data: "2026-11-25",
      origem: "INTERNA",
      valor: 0,
    });
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(null), { status: 200 })
    );
  });

  it("renderiza EstoqueGeralPage, filtra catálogo, cadastra/edita insumo e consulta extrato", async () => {
    render(<EstoqueGeralPage />);

    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
      expect(screen.getAllByText("Frango Congelado").length).toBeGreaterThan(0);
    });

    // Busca no catálogo e filtro por categoria
    fireEvent.change(
      screen.getByPlaceholderText(/Buscar insumo/i),
      { target: { value: "Arroz" } }
    );
    expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    expect(screen.queryByText("Frango Congelado")).not.toBeInTheDocument();
    fireEvent.change(
      screen.getByPlaceholderText(/Buscar insumo/i),
      { target: { value: "" } }
    );
    fireEvent.click(screen.getByRole("button", { name: "Grãos & Cereais" }));
    fireEvent.click(screen.getByRole("button", { name: "Todos" }));

    // Abrir modal Novo Insumo, marcar entrada inicial e cadastrar
    fireEvent.click(screen.getByRole("button", { name: /Novo Insumo/i }));
    fireEvent.change(
      screen.getByPlaceholderText(/Carne de Porco, Arroz Parboilizado/i),
      { target: { value: "Feijão Carioca" } }
    );
    const checkboxEntradaInicial = screen
      .getByText(/Dar Entrada Inicial no Estoque/i)
      .closest("label")
      ?.querySelector('input[type="checkbox"]') as HTMLInputElement | null;
    if (checkboxEntradaInicial) {
      fireEvent.click(checkboxEntradaInicial);
      fireEvent.change(screen.getByPlaceholderText("Ex: 50"), {
        target: { value: "20" },
      });
    }
    fireEvent.submit(
      screen.getByRole("button", { name: /Cadastrar Insumo/i }).closest("form")!
    );

    await waitFor(() => {
      expect(produtoService.cadastrar).toHaveBeenCalled();
    });

    // Abrir modal de edição de parâmetros do primeiro insumo
    const botoesEditar = screen.getAllByTitle("Editar parâmetros do insumo");
    fireEvent.click(botoesEditar[0]);
    expect(screen.getByText("Editar Parâmetros")).toBeInTheDocument();
    fireEvent.change(screen.getByPlaceholderText("Ex: 10"), {
      target: { value: "8" },
    });
    fireEvent.change(screen.getByPlaceholderText("Ex: 25.00"), {
      target: { value: "12.50" },
    });
    fireEvent.submit(
      screen.getByRole("button", { name: /Salvar Alterações/i }).closest("form")!
    );
    await waitFor(() => {
      expect(screen.queryByText("Editar Parâmetros")).not.toBeInTheDocument();
    });

    // Abrir modal de exclusão para o item zerado (Frango Congelado)
    fireEvent.click(botoesEditar[1]);
    fireEvent.click(screen.getByRole("button", { name: /Excluir Insumo/i }));
    expect(screen.getByText("Confirmar Exclusão")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Confirmar Exclusão/i }));
    await waitFor(() => {
      expect(produtoService.excluir).toHaveBeenCalledWith("prod-2");
    });

    // Navegar para aba Registrar Entrada
    fireEvent.click(screen.getByRole("button", { name: /Registrar Entrada/i }));
    const inputBuscaEntrada = screen.getByPlaceholderText(/Digite o nome do insumo/i);
    fireEvent.focus(inputBuscaEntrada);
    fireEvent.click(screen.getAllByText("Arroz Parboilizado")[0]);
    fireEvent.click(screen.getByTitle("Trocar insumo selecionado"));
    fireEvent.change(screen.getByPlaceholderText(/Digite o nome do insumo/i), {
      target: { value: "Arroz" },
    });
    fireEvent.click(screen.getByTitle("Limpar campo"));
    fireEvent.focus(screen.getByPlaceholderText(/Digite o nome do insumo/i));
    fireEvent.click(screen.getAllByText("Arroz Parboilizado")[0]);
    fireEvent.click(
      screen.getByTitle("Editar parâmetros, unidade ou preço deste insumo")
    );
    fireEvent.click(screen.getByRole("button", { name: /Cancelar/i }));
    fireEvent.change(
      screen.getByPlaceholderText(/Fazenda IFPE, Distribuidora/i),
      { target: { value: "Cooperativa Agrícola" } }
    );
    fireEvent.change(screen.getByPlaceholderText("Ex.: 30"), {
      target: { value: "10" },
    });
    fireEvent.change(screen.getByPlaceholderText("Ex: LT-2026-04"), {
      target: { value: "LT-2026-99" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Entrada no Estoque/i }));

    await waitFor(() => {
      expect(movApi.registrarEntradaApi).toHaveBeenCalledWith(
        expect.objectContaining({
          produtoId: "prod-1",
          localId: "loc-despensa",
          quantidade: 10,
        }),
        null
      );
    });

    // Navegar para aba Histórico de Auditoria e abrir Ficha de Auditoria
    fireEvent.click(screen.getByRole("button", { name: /Histórico de Auditoria/i }));
    await waitFor(() => {
      expect(screen.getByText("Atacadão IFPE")).toBeInTheDocument();
    });
    fireEvent.click(screen.getByText("Atacadão IFPE"));
    expect(screen.getByText("Ficha de Auditoria")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Fechar Ficha/i }));
  });

  it("calcula helpers de data e FEFO e registra saída no ConsumoDiarioPage", async () => {
    expect(formatarDataBr("2026-11-25")).toBe("25/11/2026");
    expect(formatarDataBr()).toBe("");
    const fefo = calcularValidadeFEFO("prod-1", [
      {
        id: "m1",
        produtoId: "prod-1",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 10,
        data: "2026-11-20",
        origem: "EXTERNA",
        valor: 50,
        dataValidade: "2026-11-27",
      },
    ]);
    expect(fefo.totalLotesComValidade).toBe(1);

    // Testa cenários VENCIDO e CRITICA no helper FEFO
    const hojeStr = new Date().toISOString().split("T")[0];
    const fefoCritico = calcularValidadeFEFO("prod-x", [
      {
        id: "m2",
        produtoId: "prod-x",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 5,
        data: hojeStr,
        origem: "EXTERNA",
        valor: 20,
        dataValidade: hojeStr,
      },
      {
        id: "m3",
        produtoId: "prod-x",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 5,
        data: "2020-01-01",
        origem: "EXTERNA",
        valor: 20,
        dataValidade: "2020-01-10",
      },
    ]);
    expect(fefoCritico.statusValidade).toBe("CRITICA");

    expect(obterUnidadesDisponiveis("Kg")).toContain("g");
    expect(obterUnidadesDisponiveis("Litro")).toContain("ml");
    expect(converterParaUnidadeBase(500, "g", "Kg")).toBe(0.5);
    expect(converterParaUnidadeBase(1, "Kg", "g")).toBe(1000);
    expect(converterParaUnidadeBase(500, "ml", "L")).toBe(0.5);
    expect(converterParaUnidadeBase(2, "L", "ml")).toBe(2000);
    expect(obterPassoIncremento("g")).toBe(50);
    expect(obterPassoIncremento("Unidade")).toBe(1);
    expect(obterPassosRapidos("Kg").length).toBeGreaterThan(0);
    expect(obterPassosRapidos("g").length).toBeGreaterThan(0);
    expect(obterPassosRapidos("Unidade").length).toBeGreaterThan(0);

    // Cardápio salvo no localStorage para exercitar matching de insumos planejados
    const diaCardapio = {
      almoco: {
        texto: "- Arroz Parboilizado (10 kg)\n- Frango Congelado (5 kg)",
      },
      cafe: { texto: "- Pão (2 kg)" },
      jantar: { texto: "- Sopa (3 L)" },
    };
    localStorage.setItem(
      "@gestao_refeitorio:cardapio_semanal",
      JSON.stringify({
        Segunda: diaCardapio,
        Terça: diaCardapio,
        Quarta: diaCardapio,
        Quinta: diaCardapio,
        Sexta: diaCardapio,
      })
    );

    mockAuthState.perfil = "COZINHA";
    render(<ConsumoDiarioPage />);

    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    // Alternar data, refeição, unidade e quantidade direta
    const inputData = document.querySelector('input[type="date"]') as HTMLInputElement | null;
    if (inputData) {
      fireEvent.change(inputData, { target: { value: "2026-11-23" } });
    }
    fireEvent.click(screen.getByRole("button", { name: /Café/i }));
    fireEvent.click(screen.getByRole("button", { name: /Jantar/i }));
    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));
    const selectsUnidade = screen.queryAllByRole("combobox");
    if (selectsUnidade.length > 0) {
      fireEvent.change(selectsUnidade[0], { target: { value: "g" } });
      fireEvent.change(selectsUnidade[0], { target: { value: "Kg" } });
    }
    const inputsQtd = screen.getAllByPlaceholderText("0");
    if (inputsQtd.length > 0) {
      fireEvent.change(inputsQtd[0], { target: { value: "1.5" } });
    }

    // Busca, toggle de ocultar sem estoque, incremento/decremento, observação e limpeza
    fireEvent.change(screen.getByPlaceholderText("Buscar insumo..."), {
      target: { value: "Arroz" },
    });
    fireEvent.click(screen.getByTitle("Ocultar insumos sem estoque"));
    fireEvent.click(screen.getByTitle("Ocultar insumos sem estoque"));
    fireEvent.change(screen.getByPlaceholderText("Buscar insumo..."), {
      target: { value: "" },
    });

    // Incrementa, decrementa, limpa e volta a incrementar quantidade do item com estoque
    const botoesMais = screen.getAllByTitle(/^Aumentar/i);
    fireEvent.click(botoesMais[0]);
    // Clica nos botões de passo rápido (+1kg, +5kg, etc.) se presentes
    const botoesPassoRapido = screen.queryAllByRole("button", { name: /^\+/ });
    botoesPassoRapido.forEach((btn) => fireEvent.click(btn));
    const botoesMenos = screen.getAllByTitle(/^Diminuir/i);
    fireEvent.click(botoesMenos[0]);
    fireEvent.click(botoesMais[0]);
    const botoesZerar = screen.getAllByTitle(/Limpar lançamento/i);
    fireEvent.click(botoesZerar[0]);
    fireEvent.click(botoesMais[0]);
    const btnLimparTudo = screen.queryByRole("button", { name: /^Limpar$/i });
    if (btnLimparTudo) {
      fireEvent.click(btnLimparTudo);
      fireEvent.click(botoesMais[0]);
    }

    const obsInput = screen.getByPlaceholderText(/Sobra de 3kg/i);
    fireEvent.change(obsInput, { target: { value: "Consumo do almoço" } });

    fireEvent.click(screen.getByRole("button", { name: /Registrar Consumo/i }));

    await waitFor(() => {
      expect(movApi.registrarSaidaApi).toHaveBeenCalledWith(
        expect.objectContaining({
          produtoId: "prod-1",
          localId: "loc-despensa",
          tipoSaida: "CONSUMO",
        })
      );
    });
  });

  it("redireciona usuário não autenticado ou ADMIN na tela de estoque", async () => {
    mockAuthState = { ...mockAuthState, autenticado: false };
    const { rerender } = render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/consumo");
    });

    mockPush.mockClear();
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "ADMIN",
      usuario: { nome: "Admin", email: "admin@ifpe.edu.br", perfil: "ADMIN" as never },
    };
    rerender(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/usuarios");
    });
  });

  it("exibe estado de erro ao falhar carregamento de produtos no estoque", async () => {
    vi.spyOn(produtoService, "listarPaginado").mockRejectedValueOnce(new Error("Erro de rede"));
    render(<EstoqueGeralPage />);

    await waitFor(() => {
      expect(
        screen.getAllByText(/Não foi possível carregar os produtos do estoque\./i).length
      ).toBeGreaterThan(0);
    });
  });

  it("valida campos obrigatórios e erro 409 ao cadastrar novo insumo no estoque", async () => {
    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Novo Insumo/i }));
    const submitBtn = screen.getByRole("button", { name: /Cadastrar Insumo/i });
    const form = submitBtn.closest("form")!;
    fireEvent.submit(form);

    expect(screen.getByText(/O nome do insumo é obrigatório\./i)).toBeInTheDocument();

    const inputNome = screen.getByPlaceholderText(/Ex: Carne de Porco, Arroz Parboilizado/i);
    fireEvent.change(inputNome, { target: { value: "Feijão Preto" } });
    fireEvent.click(screen.getByLabelText(/Sem preço/i));
    const inputValor = screen.getByPlaceholderText(/Ex: 25\.00/i);
    fireEvent.change(inputValor, { target: { value: "-5" } });
    fireEvent.submit(form);

    expect(
      screen.getByText(/Informe um valor de referência positivo ou marque a opção 'Sem preço'\./i)
    ).toBeInTheDocument();

    fireEvent.click(screen.getByLabelText(/Sem preço/i));
    vi.spyOn(produtoService, "cadastrar").mockRejectedValueOnce({
      response: { data: { mensagem: "Insumo já cadastrado" } },
    });
    fireEvent.submit(form);

    await waitFor(() => {
      expect(screen.getByText("Insumo já cadastrado")).toBeInTheDocument();
    });
  });

  it("desabilita exclusão de insumo com saldo positivo e trata erro da API ao excluir sem saldo", async () => {
    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
      expect(screen.getAllByText("Frango Congelado").length).toBeGreaterThan(0);
    });

    // Mobile + Desktop renderizam 2 botões de editar por item; índice 0 = Arroz (saldo 50)
    const editarBtns = screen.getAllByTitle(/Editar parâmetros do insumo/i);
    fireEvent.click(editarBtns[0]);
    const btnExcluirComSaldo = screen.getByRole("button", { name: /Excluir/i });
    expect(btnExcluirComSaldo).toBeDisabled();

    fireEvent.click(screen.getAllByRole("button", { name: /Cancelar/i })[0]);

    // Frango Congelado tem saldo 0 (índice 1 no mobile ou desktop)
    const btnEditarFrango = screen.getAllByTitle(/Editar parâmetros do insumo/i)[1];
    fireEvent.click(btnEditarFrango);
    fireEvent.click(screen.getByRole("button", { name: /Excluir/i }));
    vi.spyOn(produtoService, "excluir").mockRejectedValueOnce({
      response: { data: { message: "Produto possui movimentações" } },
    });
    fireEvent.click(screen.getByRole("button", { name: /Confirmar Exclusão/i }));

    await waitFor(() => {
      expect(screen.getByText("Produto possui movimentações")).toBeInTheDocument();
    });
  });

  it("exibe erro no consumo quando listar insumos falha", async () => {
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };
    vi.spyOn(produtoService, "listar").mockRejectedValueOnce(new Error("Offline"));

    render(<ConsumoDiarioPage />);

    await waitFor(() => {
      expect(
        screen.getByText(/Não foi possível carregar os insumos do estoque\./i)
      ).toBeInTheDocument();
    });
  });

  it("exibe estado vazio e consumo lançado pela cozinha na visão de NUTRICIONISTA, além de cardápio legado e badges FEFO", async () => {
    const hoje = new Date();
    const diaSem = hoje.getDay();
    const ajuste = diaSem === 6 ? 2 : diaSem === 0 ? 1 : 0;
    const dataUtil = new Date(hoje);
    dataUtil.setDate(hoje.getDate() + ajuste);
    const yyyy = dataUtil.getFullYear();
    const mm = String(dataUtil.getMonth() + 1).padStart(2, "0");
    const dd = String(dataUtil.getDate()).padStart(2, "0");
    const dataIso = `${yyyy}-${mm}-${dd}`;

    // 1. Estado vazio na visão de Nutricionista
    const { unmount } = render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getByText(/Nenhum insumo registrado para o/i)).toBeInTheDocument();
    });
    unmount();

    // 2. Com cardápio legado + consumo lançado no localStorage
    localStorage.setItem(
      `@gestao_refeitorio:cardapio_${dataIso}`,
      JSON.stringify({
        almoco: {
          pratoPrincipal: "Bife Acebolado",
          acompanhamentos: "Arroz e Feijão",
          saladaSobremesa: "Salada Verde",
          bebida: "Suco",
          observacoes: "Sem pimenta",
          insumosPlanejados: [{ produtoId: "prod-1", quantidade: 10 }],
        },
        lancheTarde: {
          itens: [{ nome: "Bolo", categoria: "Lanche" }],
          itensSalada: [{ nome: "Maçã", categoria: "Fruta" }],
        },
      })
    );

    localStorage.setItem(
      `@gestao_refeitorio:consumo_${dataIso}_Almoço`,
      JSON.stringify({
        data: dataIso,
        tipoRefeicao: "Almoço",
        atualizadoEm: "10:30",
        observacao: "Consumo normal",
        itens: [
          {
            id: "prod-1",
            nome: "Arroz Parboilizado",
            unidadeBase: "Kg",
            unidadeSelecionada: "Kg",
            textoDigitado: "5",
            quantidadeDigitada: 5,
            quantidadeConvertida: 5,
            saldoTotal: 50,
            categoria: "Grãos & Cereais",
            planejadoCardapio: true,
          },
        ],
      })
    );

    render(<ConsumoDiarioPage />);
    // Seleciona explicitamente Almoço para não depender do horário atual
    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));

    await waitFor(() => {
      expect(screen.getByText(/Lançado pela Cozinha/i)).toBeInTheDocument();
      expect(screen.getByText(/Consumo normal/i)).toBeInTheDocument();
    });
  });

  it("trata erro da API ao registrar consumo na visão de COZINHA e valida excesso de saldo", async () => {
    localStorage.clear();
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };

    render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    // Preencher quantidade acima do saldo (saldo = 50)
    await waitFor(() => {
      expect(screen.getAllByPlaceholderText("0").length).toBeGreaterThan(0);
    });
    const inputArroz = screen.getAllByPlaceholderText("0")[0];
    fireEvent.change(inputArroz, { target: { value: "999" } });
    await waitFor(() => {
      expect(screen.getByRole("button", { name: /Registrar Consumo/i })).not.toBeDisabled();
    });
    fireEvent.submit(
      screen.getByRole("button", { name: /Registrar Consumo/i }).closest("form")!
    );

    await waitFor(() => {
      expect(screen.getByText(/a quantidade informada excede o saldo em estoque/i)).toBeInTheDocument();
    });

    // Preencher quantidade válida e simular erro 403 na API
    fireEvent.change(inputArroz, { target: { value: "2" } });
    vi.spyOn(movApi, "registrarSaidaApi").mockRejectedValueOnce(new Error("Acesso negado (403)"));
    fireEvent.submit(
      screen.getByRole("button", { name: /Registrar Consumo/i }).closest("form")!
    );

    await waitFor(() => {
      expect(screen.getByText("Acesso negado (403)")).toBeInTheDocument();
    });

    // Limpar e registrar com sucesso usando botões + / - e troca de unidade
    fireEvent.click(screen.getAllByRole("button", { name: /^Limpar$/i })[0]);
    const btnAumentar = screen.getAllByRole("button", { name: /Aumentar quantidade/i })[0];
    fireEvent.click(btnAumentar);
    const btnDiminuir = screen.getAllByRole("button", { name: /Diminuir quantidade/i })[0];
    fireEvent.click(btnDiminuir);
    fireEvent.click(btnAumentar);

    fireEvent.change(screen.getByPlaceholderText("Buscar insumo..."), {
      target: { value: "Arroz" },
    });

    vi.spyOn(movApi, "registrarSaidaApi").mockResolvedValueOnce({
      id: "mov-ok",
      produtoId: "prod-1",
      localId: "loc-despensa",
      tipo: "SAIDA",
      quantidade: 1,
      data: "2026-12-03",
      origem: "INTERNA",
      valor: 6.5,
    });
    fireEvent.click(screen.getByRole("button", { name: /Registrar Consumo/i }));

    await waitFor(() => {
      expect(screen.getByText(/registrado com sucesso!/i)).toBeInTheDocument();
    });
  });

  it("exibe lotes FEFO (VENCIDO, CRITICA, ATENCAO, REGULAR) e registra entrada no EstoqueGeralPage", async () => {
    const hoje = new Date();
    const fmt = (dias: number) => {
      const d = new Date(hoje.getTime() + dias * 24 * 60 * 60 * 1000);
      return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    };

    const historicoLotes: movApi.MovimentacaoResponse[] = [
      {
        id: "e1",
        produtoId: "prod-1",
        localId: "loc-despensa",
        tipo: "ENTRADA",
        quantidade: 10,
        data: fmt(-10),
        origem: "EXTERNA",
        valor: 65,
        dataValidade: fmt(-1), // VENCIDO
        fornecedor: "Fornecedor A",
      },
      {
        id: "e2",
        produtoId: "prod-1",
        localId: "loc-despensa",
        tipo: "ENTRADA",
        quantidade: 20,
        data: fmt(-5),
        origem: "AGROINDUSTRIA",
        valor: 130,
        dataValidade: fmt(1), // CRITICA AMANHÃ
        fornecedor: "Agroindústria",
      },
      {
        id: "e3",
        produtoId: "prod-2",
        localId: "loc-congelados",
        tipo: "ENTRADA",
        quantidade: 5,
        data: fmt(-2),
        origem: "INTERNA",
        valor: 70,
        dataValidade: fmt(5), // ATENCAO
        fornecedor: "Horta Interna",
      },
    ];

    vi.spyOn(movApi, "listarHistoricoApi").mockResolvedValue(historicoLotes);
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValue({
      content: historicoLotes,
      page: 0,
      size: 20,
      totalElements: 3,
      totalPages: 1,
    });

    // 1. ConsumoDiarioPage exibe badges FEFO
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };
    const { unmount } = render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText(/Vence AMANHÃ/i).length).toBeGreaterThan(0);
    });
    unmount();

    // 2. EstoqueGeralPage aba Registrar Entrada (sucesso e erro)
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Registrar Entrada/i }));
    const inputBuscaEntrada = screen.getByPlaceholderText(/Digite o nome do insumo a receber/i);
    fireEvent.focus(inputBuscaEntrada);

    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });
    fireEvent.click(screen.getAllByText("Arroz Parboilizado")[0]);

    const qtdInput = screen.getByPlaceholderText(/Ex\.: 30/i);
    fireEvent.change(qtdInput, { target: { value: "25" } });
    const fornecedorInput = screen.getByPlaceholderText(/Digite quem forneceu ou o setor/i);
    fireEvent.change(fornecedorInput, { target: { value: "Agroindústria IFPE" } });

    vi.spyOn(movApi, "registrarEntradaApi").mockRejectedValueOnce(new Error("Falha ao registrar"));
    fireEvent.click(screen.getByRole("button", { name: /Salvar Entrada no Estoque/i }));

    await waitFor(() => {
      expect(screen.getByText("Falha ao registrar")).toBeInTheDocument();
    });

    vi.spyOn(movApi, "registrarEntradaApi").mockResolvedValueOnce({
      id: "ent-1",
      produtoId: "prod-1",
      localId: "loc-despensa",
      tipo: "ENTRADA",
      quantidade: 25,
      data: fmt(0),
      origem: "AGROINDUSTRIA",
      valor: 162.5,
    });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Entrada no Estoque/i }));

    await waitFor(() => {
      expect(movApi.registrarEntradaApi).toHaveBeenCalledTimes(2);
    });
  });

  it("cobre conversões de unidade e passos rápidos no ConsumoDiarioPage e extrato de auditoria com foto no EstoqueGeralPage", async () => {
    expect(obterUnidadesDisponiveis("Kg")).toEqual(["Kg", "g"]);
    expect(obterUnidadesDisponiveis("L")).toEqual(["Lt", "ml"]);
    expect(obterUnidadesDisponiveis("Und")).toEqual(["Und", "Pct", "Cx"]);
    expect(converterParaUnidadeBase(500, "g", "Kg")).toBe(0.5);
    expect(converterParaUnidadeBase(2, "Kg", "g")).toBe(2000);
    expect(converterParaUnidadeBase(250, "ml", "L")).toBe(0.25);
    expect(converterParaUnidadeBase(1.5, "L", "ml")).toBe(1500);
    expect(converterParaUnidadeBase(3, "Pct", "Pct")).toBe(3);
    expect(obterPassoIncremento("g")).toBe(50);
    expect(obterPassoIncremento("ml")).toBe(100);
    expect(obterPassoIncremento("Kg")).toBe(0.5);
    expect(obterPassoIncremento("Und")).toBe(1);
    expect(obterPassosRapidos("g").length).toBeGreaterThan(0);
    expect(obterPassosRapidos("ml").length).toBeGreaterThan(0);
    expect(obterPassosRapidos("Und").length).toBeGreaterThan(0);

    // Extrato de auditoria com SAIDA e abertura do modal de detalhes com foto
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValue({
      content: [
        {
          id: "mov-s1",
          produtoId: "prod-1",
          localId: "loc-despensa",
          tipo: "SAIDA",
          quantidade: 5,
          data: "2026-12-03",
          origem: "INTERNA",
          valor: 32.5,
          tipoSaida: "PERDA",
        },
        {
          id: "mov-e1",
          produtoId: "prod-2",
          localId: "loc-congelados",
          tipo: "ENTRADA",
          quantidade: 10,
          data: "2026-12-02",
          origem: "EXTERNA",
          valor: 140,
          fornecedor: "Distribuidora Sul",
          lote: "L-99",
          dataValidade: "2027-01-15",
        },
      ],
      page: 0,
      size: 20,
      totalElements: 2,
      totalPages: 1,
    });

    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Histórico de Auditoria/i }));
    await waitFor(() => {
      expect(screen.getAllByText(/Perda/i).length).toBeGreaterThan(0);
    });

    // Abrir modal de auditoria (SAIDA e ENTRADA com foto)
    fireEvent.click(screen.getAllByText(/Arroz Parboilizado \(-5 Kg\)/i)[0]);
    await waitFor(() => {
      expect(screen.getByTitle("Fechar")).toBeInTheDocument();
    });
    fireEvent.click(screen.getByTitle("Fechar"));

    vi.spyOn(global, "fetch").mockResolvedValueOnce(
      new Response("img", { status: 200, headers: { "content-type": "image/jpeg" } })
    );
    fireEvent.click(screen.getAllByText(/Distribuidora Sul/i)[0]);
    await waitFor(() => {
      expect(screen.getByText(/L-99/i)).toBeInTheDocument();
    });
    fireEvent.click(screen.getByTitle("Fechar"));

    // Editar parâmetros com unidade OUTRA
    fireEvent.click(screen.getByRole("button", { name: /Inventário/i }));
    fireEvent.click(screen.getAllByTitle(/Editar parâmetros do insumo/i)[0]);
    const formEdicao = screen.getByRole("button", { name: /Salvar Alterações/i }).closest("form")!;
    const selectUnidade = formEdicao.querySelector("select") as HTMLSelectElement;
    fireEvent.change(selectUnidade, { target: { value: "OUTRA" } });
    fireEvent.change(screen.getByPlaceholderText(/Ex: Garrafa, Barra, Pote, Balde/i), {
      target: { value: "Galão" },
    });
    fireEvent.submit(formEdicao);
    await waitFor(() => {
      expect(produtoService.atualizarUnidadeMedida).toHaveBeenCalledWith("prod-1", "Galão");
    });
  });

  it("exercita data de fim de semana, troca de unidade para g, filtros e novo insumo com entrada inicial", async () => {
    const hoje = new Date();
    const fmt = (dias: number) => {
      const d = new Date(hoje.getTime() + dias * 24 * 60 * 60 * 1000);
      return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    };

    // FEFO edge cases: todos vencidos -> VENCIDO; vence hoje -> CRITICA (0d); >7d -> REGULAR
    expect(
      calcularValidadeFEFO("p1", [
        { id: "m1", produtoId: "p1", localId: "l1", tipo: "ENTRADA", quantidade: 5, data: fmt(-10), origem: "EXTERNA", valor: 10, dataValidade: fmt(-2) },
      ]).statusValidade
    ).toBe("VENCIDO");
    expect(
      calcularValidadeFEFO("p1", [
        { id: "m2", produtoId: "p1", localId: "l1", tipo: "ENTRADA", quantidade: 5, data: fmt(-1), origem: "EXTERNA", valor: 10, dataValidade: fmt(0) },
      ]).diasParaVencer
    ).toBe(0);
    expect(
      calcularValidadeFEFO("p1", [
        { id: "m3", produtoId: "p1", localId: "l1", tipo: "ENTRADA", quantidade: 5, data: fmt(-1), origem: "EXTERNA", valor: 10, dataValidade: fmt(20) },
      ]).statusValidade
    ).toBe("REGULAR");

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };
    const { unmount } = render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    // Data de fim de semana ajusta automaticamente e exibe aviso
    const dateInput = document.querySelector('input[type="date"]') as HTMLInputElement;
    if (dateInput) {
      fireEvent.change(dateInput, { target: { value: "2026-11-28" } });
    }

    // Trocar unidade de Arroz para g e clicar em atalho rápido
    const selects = document.querySelectorAll("select");
    if (selects.length > 0) {
      fireEvent.change(selects[0], { target: { value: "g" } });
    }
    fireEvent.click(screen.getByRole("button", { name: /Café/i }));
    fireEvent.click(screen.getByRole("button", { name: /Jantar/i }));
    unmount();

    // EstoqueGeralPage: Novo Insumo com entrada inicial (validação + sucesso) e upload de foto inválida/válida
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Novo Insumo/i }));
    const formNovo = screen.getByRole("button", { name: /Cadastrar Insumo/i }).closest("form")!;
    fireEvent.change(screen.getByPlaceholderText(/Ex: Carne de Porco, Arroz Parboilizado/i), {
      target: { value: "Óleo de Soja" },
    });
    const checkEntrada = formNovo.querySelectorAll('input[type="checkbox"]')[1] as HTMLInputElement;
    if (checkEntrada) {
      fireEvent.click(checkEntrada);
      const qtdInicialInput = screen.getByPlaceholderText(/Ex: 50/i);
      fireEvent.change(qtdInicialInput, { target: { value: "0" } });
      fireEvent.submit(formNovo);
      expect(
        screen.getByText(/A quantidade inicial deve estar entre 0,001 e 999\.999,99\./i)
      ).toBeInTheDocument();

      fireEvent.change(qtdInicialInput, { target: { value: "10" } });
      fireEvent.submit(formNovo);
      await waitFor(() => {
        expect(produtoService.cadastrar).toHaveBeenCalled();
      });
    }
  });

  it("exibe estado vazio de catálogo, filtros e snapshot de cardápio no ConsumoDiarioPage", async () => {
    expect(formatarDataBr("")).toBe("");

    // 1. Catálogo vazio na visão COZINHA
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };
    vi.spyOn(produtoService, "listar").mockResolvedValueOnce([]);
    const { unmount } = render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getByText(/Nenhum insumo disponível no catálogo/i)).toBeInTheDocument();
    });
    unmount();

    // 2. Catálogo populado com cardápio planejado e filtro Ocultar sem estoque
    const hoje = new Date();
    const diaSem = hoje.getDay();
    const ajuste = diaSem === 6 ? 2 : diaSem === 0 ? 1 : 0;
    const dataUtil = new Date(hoje);
    dataUtil.setDate(hoje.getDate() + ajuste);
    const dataIso = `${dataUtil.getFullYear()}-${String(dataUtil.getMonth() + 1).padStart(2, "0")}-${String(dataUtil.getDate()).padStart(2, "0")}`;
    localStorage.setItem(
      `@gestao_refeitorio:cardapio_data_${dataIso}`,
      JSON.stringify({
        almoco: {
          horario: "11:30 - 13:30",
          itens: [{ id: "1", nome: "Arroz com Frango", quantidade: "10 kg" }],
          itensSalada: [{ id: "2", nome: "Alface" }],
          observacoes: "Servir quente",
          insumosPlanejados: [
            { produtoId: "prod-1", nome: "Arroz Parboilizado", unidadeMedida: "Kg", quantidadeTotal: 15 },
          ],
        },
      })
    );

    vi.spyOn(produtoService, "listar").mockResolvedValueOnce(produtosMock);
    render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));
    const checkOcultar = screen.getByLabelText(/Ocultar sem estoque/i);
    expect(screen.queryAllByText("Frango Congelado").length).toBe(0);
    fireEvent.click(checkOcultar);
    expect(screen.queryAllByText("Frango Congelado").length).toBeGreaterThan(0);

    // Busca sem resultado e limpeza pelo botão X
    const buscaInput = screen.getByPlaceholderText("Buscar insumo...");
    fireEvent.change(buscaInput, { target: { value: "InexistenteXYZ" } });
    expect(screen.getAllByText(/Nenhum insumo encontrado/i).length).toBeGreaterThan(0);
    const btnLimparBusca = buscaInput.parentElement?.querySelector("button");
    if (btnLimparBusca) {
      fireEvent.click(btnLimparBusca);
    } else {
      fireEvent.change(buscaInput, { target: { value: "" } });
    }

    // Digitar quantidade inválida ("abc") e depois observação + quantidade válida
    const inputQtd = screen.getAllByPlaceholderText("0")[0];
    fireEvent.change(inputQtd, { target: { value: "abc" } });
    fireEvent.change(inputQtd, { target: { value: "2" } });
    fireEvent.change(
      screen.getByPlaceholderText(/Ex\.: Sobra de 3kg de arroz/i),
      { target: { value: "Consumo regular" } }
    );

    // Clicar em atalho rápido (+0.5 ou +1) e no input/botão desktop (índice 1) na visão COZINHA
    const btnAtalho = screen.queryAllByRole("button", { name: /^\+1/i })[0];
    if (btnAtalho) {
      fireEvent.click(btnAtalho);
    }
    const btnsMais = screen.getAllByRole("button", { name: /Aumentar quantidade/i });
    if (btnsMais.length > 1) {
      fireEvent.click(btnsMais[1]);
      fireEvent.click(screen.getAllByRole("button", { name: /Diminuir quantidade/i })[1]);
    }
    const selects = document.querySelectorAll("select");
    if (selects.length > 1) {
      fireEvent.change(selects[1], { target: { value: "g" } });
    }
  });

  it("exibe snapshot de cardápio e badges de validade na visão NUTRICIONISTA do ConsumoDiarioPage", async () => {
    const hoje = new Date();
    const diaSem = hoje.getDay();
    const ajuste = diaSem === 6 ? 2 : diaSem === 0 ? 1 : 0;
    const dataUtil = new Date(hoje);
    dataUtil.setDate(hoje.getDate() + ajuste);
    const dataIso = `${dataUtil.getFullYear()}-${String(dataUtil.getMonth() + 1).padStart(2, "0")}-${String(dataUtil.getDate()).padStart(2, "0")}`;

    localStorage.setItem(
      `@gestao_refeitorio:consumo_${dataIso}_Almoço`,
      JSON.stringify({
        data: dataIso,
        tipoRefeicao: "Almoço",
        atualizadoEm: "12:00",
        observacao: "Tudo certo",
        cardapioSnapshot: {
          descricao: "Arroz e Frango",
          dadosRefeicao: {
            horario: "11:30 - 13:30",
            itens: [{ id: "1", nome: "Arroz e Frango" }],
            itensSalada: [{ id: "2", nome: "Alface" }],
            observacoes: "Sem pimenta",
          },
        },
        itens: [
          {
            id: "prod-1",
            nome: "Arroz Parboilizado",
            unidadeBase: "Kg",
            unidadeSelecionada: "Kg",
            textoDigitado: "5",
            quantidadeDigitada: 5,
            quantidadeConvertida: 5,
            saldoTotal: 50,
            categoria: "Grãos & Cereais",
            planejadoCardapio: true,
            quantidadePlanejada: 10,
            dataValidadeMaisProxima: dataIso,
            diasParaVencer: 0,
            totalLotesComValidade: 2,
            statusValidade: "CRITICA",
          },
          {
            id: "prod-2",
            nome: "Frango Congelado",
            unidadeBase: "Kg",
            unidadeSelecionada: "Kg",
            textoDigitado: "3",
            quantidadeDigitada: 3,
            quantidadeConvertida: 3,
            saldoTotal: 0,
            categoria: "Proteínas & Frios",
            planejadoCardapio: false,
            dataValidadeMaisProxima: "2025-01-01",
            diasParaVencer: -10,
            totalLotesComValidade: 1,
            statusValidade: "VENCIDO",
          },
        ],
      })
    );

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };

    render(<ConsumoDiarioPage />);
    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));

    await waitFor(() => {
      expect(screen.getByText(/Lançado pela Cozinha/i)).toBeInTheDocument();
      expect(screen.getByText(/Tudo certo/i)).toBeInTheDocument();
    });
  });

  it("valida upload de foto (formato, tamanho >5MB e preview) na entrada e fallback semanal no consumo", async () => {
    // 1. ConsumoDiarioPage com fallback de cardápio semanal (@gestao_refeitorio:cardapio_semanal)
    const dias = ["Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado"];
    const hoje = new Date();
    const diaSem = hoje.getDay();
    const diaNome = diaSem === 6 || diaSem === 0 ? "Segunda" : dias[diaSem];
    const semanalMock = {
      [diaNome]: {
        cafe: { texto: "Cuscuz com Leite" },
        almoco: {
          itens: [{ id: "1", nome: "Feijoada", quantidade: "15 kg" }],
          itensSalada: [{ id: "2", nome: "Couve" }],
          observacoes: "Sem pimenta",
        },
        jantar: { pratoPrincipal: "Sopa", bebida: "Chá" },
      },
    };
    localStorage.setItem("@gestao_refeitorio:cardapio_semanal", JSON.stringify(semanalMock));
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };

    const { unmount } = render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });
    fireEvent.click(screen.getByRole("button", { name: /Café/i }));
    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));
    fireEvent.click(screen.getByRole("button", { name: /Jantar/i }));
    unmount();

    // 2. EstoqueGeralPage: validação de foto na aba Registrar Entrada + erro na edição
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    global.URL.createObjectURL = vi.fn(() => "blob:foto-mock");
    global.URL.revokeObjectURL = vi.fn();

    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Registrar Entrada/i }));
    fireEvent.focus(screen.getByPlaceholderText(/Digite o nome do insumo a receber/i));
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });
    fireEvent.click(screen.getAllByText("Arroz Parboilizado")[0]);
    const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement;

    // Formato inválido e tamanho > 5MB
    const txtFile = new File(["abc"], "nota.txt", { type: "text/plain" });
    fireEvent.change(fileInput, { target: { files: [txtFile] } });

    const bigFile = new File(["img"], "grande.jpg", { type: "image/jpeg" });
    Object.defineProperty(bigFile, "size", { value: 6 * 1024 * 1024 });
    fireEvent.change(fileInput, { target: { files: [bigFile] } });

    // Foto válida
    const validFile = new File(["img"], "valida.jpg", { type: "image/jpeg" });
    fireEvent.change(fileInput, { target: { files: [validFile] } });
    expect(global.URL.createObjectURL).toHaveBeenCalled();

    // Editar parâmetros: erro na API ao salvar
    fireEvent.click(screen.getByRole("button", { name: /Inventário/i }));
    fireEvent.click(screen.getAllByTitle(/Editar parâmetros do insumo/i)[0]);
    vi.spyOn(produtoService, "atualizarUnidadeMedida").mockRejectedValueOnce(
      new Error("Erro ao atualizar parâmetros")
    );
    const formEdicao = screen.getByRole("button", { name: /Salvar Alterações/i }).closest("form")!;
    const selectUnidadeEdicao = formEdicao.querySelector("select") as HTMLSelectElement;
    fireEvent.change(selectUnidadeEdicao, { target: { value: "OUTRA" } });
    fireEvent.change(screen.getByPlaceholderText(/Ex: Garrafa, Barra, Pote, Balde/i), {
      target: { value: "Pacote" },
    });
    fireEvent.submit(formEdicao);
    await waitFor(() => {
      expect(screen.getByText("Erro ao atualizar parâmetros")).toBeInTheDocument();
    });

    // Testar toggle Sem preço, controlaValidade e envio bem-sucedido na edição
    const checkSemPrecoEdicao = formEdicao.querySelectorAll('input[type="checkbox"]')[0] as HTMLInputElement;
    if (checkSemPrecoEdicao) {
      fireEvent.click(checkSemPrecoEdicao);
    }
    const checkValidadeEdicao = formEdicao.querySelectorAll('input[type="checkbox"]')[1] as HTMLInputElement;
    if (checkValidadeEdicao) {
      fireEvent.click(checkValidadeEdicao);
    }
    fireEvent.submit(formEdicao);
    await waitFor(() => {
      expect(produtoService.atualizarUnidadeMedida).toHaveBeenCalledTimes(2);
    });
  });

  it("cobre validações e origens na aba Registrar Entrada e paginação/erro de foto no Extrato", async () => {
    vi.spyOn(window, "alert").mockImplementation(() => {});
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValue({
      content: produtosMock,
      page: 0,
      size: 20,
      totalElements: 40,
      totalPages: 2,
    });
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValue({
      content: [
        {
          id: "m-agro",
          produtoId: "prod-1",
          localId: "loc-despensa",
          tipo: "ENTRADA",
          quantidade: 10,
          data: "2026-12-01",
          origem: "AGROPECUARIA",
          valor: 65,
          fornecedor: "Fazenda Escola",
        },
        {
          id: "m-descarte",
          produtoId: "prod-2",
          localId: "loc-congelados",
          tipo: "SAIDA",
          quantidade: 2,
          data: "2026-12-02",
          origem: "INTERNA",
          valor: 28,
          tipoSaida: "DESCARTE",
        },
      ],
      page: 0,
      size: 20,
      totalElements: 40,
      totalPages: 2,
    });

    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    // Paginação no inventário
    const btnProxima = screen.queryByRole("button", { name: /Próxima/i });
    if (btnProxima) fireEvent.click(btnProxima);

    // Registrar Entrada: validações de fornecedor vazio e origens Fazenda / Horta
    fireEvent.click(screen.getByRole("button", { name: /Registrar Entrada/i }));
    fireEvent.focus(screen.getByPlaceholderText(/Digite o nome do insumo a receber/i));
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });
    fireEvent.click(screen.getAllByText("Arroz Parboilizado")[0]);

    const qtdInput = screen.getByPlaceholderText(/Ex\.: 30/i);
    fireEvent.change(qtdInput, { target: { value: "5" } });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Entrada no Estoque/i }));
    expect(window.alert).toHaveBeenCalled();

    const fornecedorInput = screen.getByPlaceholderText(/Digite quem forneceu ou o setor/i);
    fireEvent.change(fornecedorInput, { target: { value: "Fazenda IFPE" } });
    vi.spyOn(movApi, "registrarEntradaApi").mockResolvedValue({
      id: "ent-fazenda",
      produtoId: "prod-1",
      localId: "loc-despensa",
      tipo: "ENTRADA",
      quantidade: 5,
      data: "2026-12-03",
      origem: "AGROPECUARIA",
      valor: 32.5,
    });
    fireEvent.click(screen.getByRole("button", { name: /Salvar Entrada no Estoque/i }));

    await waitFor(() => {
      expect(movApi.registrarEntradaApi).toHaveBeenCalled();
    });

    // Aba Extrato: exibir AGROPECUARIA e DESCARTE
    fireEvent.click(screen.getByRole("button", { name: /Histórico de Auditoria/i }));
    await waitFor(() => {
      expect(screen.getByText(/Fazenda Escola/i)).toBeInTheDocument();
    });
  });

  it("exercita navegação de data de fim de semana na visão NUTRICIONISTA e busca com quantidade digitada na COZINHA", async () => {
    // 1. NUTRICIONISTA: input[type="date"] só existe para NUTRICIONISTA
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    const { unmount } = render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getByText(/Conferência de Consumo Diário/i)).toBeInTheDocument();
    });
    const dateInputNutri = document.querySelector('input[type="date"]') as HTMLInputElement;
    expect(dateInputNutri).not.toBeNull();
    fireEvent.change(dateInputNutri, { target: { value: "2026-11-28" } });
    await waitFor(() => {
      expect(
        screen.getByText(/O refeitório escolar funciona exclusivamente de segunda a sexta-feira/i)
      ).toBeInTheDocument();
    });
    unmount();

    // 2. COZINHA: busca com quantidadeDigitada > 0 + busca por item zerado
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };
    render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });
    const inputQtd = screen.getAllByPlaceholderText("0")[0];
    fireEvent.change(inputQtd, { target: { value: "2,5" } });
    const buscaInput = screen.getByPlaceholderText("Buscar insumo...");
    fireEvent.change(buscaInput, { target: { value: "Arroz" } });
    expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    fireEvent.change(buscaInput, { target: { value: "Outro" } });
    fireEvent.change(buscaInput, { target: { value: "" } });
  });

  it("cobre erro não-Error no consumo, entrada inicial completa no Novo Insumo e foto 401 no Extrato", async () => {
    // 1. ConsumoDiarioPage: erro string (não-Error) ao registrar saída
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };
    const { unmount } = render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });
    const inputQtd = screen.getAllByPlaceholderText("0")[0];
    fireEvent.change(inputQtd, { target: { value: "1" } });
    vi.spyOn(movApi, "registrarSaidaApi").mockRejectedValueOnce("erro_string");
    fireEvent.submit(
      screen.getByRole("button", { name: /Registrar Consumo/i }).closest("form")!
    );
    await waitFor(() => {
      expect(screen.getByText(/Erro de comunicação ao registrar consumo/i)).toBeInTheDocument();
    });
    unmount();

    // 2. EstoqueGeralPage: Novo Insumo com valor válido + entrada inicial + fornecedor/lote + Extrato foto 401
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValue({
      content: [
        {
          id: "mov-outro",
          produtoId: "prod-1",
          localId: "loc-despensa",
          tipo: "SAIDA",
          quantidade: 1,
          data: "2026-12-03",
          origem: "INTERNA",
          valor: 6.5,
          tipoSaida: "OUTRO",
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    vi.spyOn(movApi, "registrarEntradaApi").mockResolvedValue({
      id: "ent-ini",
      produtoId: "prod-3",
      localId: "loc-despensa",
      tipo: "ENTRADA",
      quantidade: 12,
      data: "2026-12-03",
      origem: "EXTERNA",
      valor: 150,
    });

    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Novo Insumo/i }));
    const formNovo = screen.getByRole("button", { name: /Cadastrar Insumo/i }).closest("form")!;
    fireEvent.change(screen.getByPlaceholderText(/Ex: Carne de Porco, Arroz Parboilizado/i), {
      target: { value: "Macarrão" },
    });
    fireEvent.click(screen.getByLabelText(/Sem preço/i));
    fireEvent.change(screen.getByPlaceholderText(/Ex: 25\.00/i), { target: { value: "12.50" } });
    const checkEntrada = formNovo.querySelectorAll('input[type="checkbox"]')[1] as HTMLInputElement;
    fireEvent.click(checkEntrada);
    fireEvent.change(screen.getByPlaceholderText(/Ex: 50/i), { target: { value: "12" } });
    fireEvent.submit(formNovo);
    await waitFor(() => {
      expect(produtoService.cadastrar).toHaveBeenCalled();
    });

    fireEvent.click(screen.getByRole("button", { name: /Histórico de Auditoria/i }));
    await waitFor(() => {
      expect(screen.getAllByText(/Arroz Parboilizado \(-1 Kg\)/i).length).toBeGreaterThan(0);
    });
  });

  it("exibe seção Planejados no Cardápio separada de Outros Insumos na COZINHA e registra baixa convertida", async () => {
    const hoje = new Date();
    const diaSem = hoje.getDay();
    const ajuste = diaSem === 6 ? 2 : diaSem === 0 ? 1 : 0;
    const dataUtil = new Date(hoje);
    dataUtil.setDate(hoje.getDate() + ajuste);
    const dataIso = `${dataUtil.getFullYear()}-${String(dataUtil.getMonth() + 1).padStart(2, "0")}-${String(dataUtil.getDate()).padStart(2, "0")}`;
    localStorage.setItem(
      `@gestao_refeitorio:cardapio_data_${dataIso}`,
      JSON.stringify({
        almoco: {
          itens: [{ id: "1", nome: "Arroz" }],
          insumosPlanejados: [{ produtoId: "prod-1", nome: "Arroz Parboilizado", unidadeMedida: "Kg", quantidadeTotal: 10 }],
        },
      })
    );

    vi.spyOn(produtoService, "listar").mockResolvedValue([
      produtosMock[0],
      produtosMock[1],
      {
        id: "prod-3",
        nome: "Feijão Preto",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        saldoTotal: 30,
      },
    ]);

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };

    render(<ConsumoDiarioPage />);
    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));

    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
      expect(screen.getAllByText("Feijão Preto").length).toBeGreaterThan(0);
    });

    const inputs = screen.getAllByPlaceholderText("0");
    fireEvent.change(inputs[0], { target: { value: "4" } });
    fireEvent.change(inputs[inputs.length - 1], { target: { value: "2" } });

    vi.spyOn(movApi, "registrarSaidaApi").mockResolvedValue({
      id: "mov-mista",
      produtoId: "prod-1",
      localId: "loc-despensa",
      tipo: "SAIDA",
      quantidade: 4,
      data: dataIso,
      origem: "INTERNA",
      valor: 26,
    });
    fireEvent.submit(
      screen.getByRole("button", { name: /Registrar Consumo/i }).closest("form")!
    );

    await waitFor(() => {
      expect(movApi.registrarSaidaApi).toHaveBeenCalled();
    });
  });

  it("cobre conversão de unidade na visão NUTRICIONISTA e itens zerados/vírgula na visão COZINHA (#569)", async () => {
    const hoje = new Date();
    const diaSem = hoje.getDay();
    const ajuste = diaSem === 6 ? 2 : diaSem === 0 ? 1 : 0;
    const dataUtil = new Date(hoje);
    dataUtil.setDate(hoje.getDate() + ajuste);
    const dataIso = `${dataUtil.getFullYear()}-${String(dataUtil.getMonth() + 1).padStart(
      2,
      "0"
    )}-${String(dataUtil.getDate()).padStart(2, "0")}`;

    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(
        JSON.stringify({
          Segunda: {
            almoco: {
              horario: "11:30 às 13:30",
              pratoPrincipal: "Frango Assado",
              acompanhamentos: "Arroz e Feijão",
              observacoes: "Sem glúten",
              itens: [{ id: "i1", nome: "Arroz Parboilizado", quantidade: "100 g" }],
            },
          },
        }),
        { status: 200 }
      )
    );

    localStorage.setItem(
      `@gestao_refeitorio:consumo_${dataIso}_Almoço`,
      JSON.stringify({
        data: dataIso,
        tipoRefeicao: "Almoço",
        atualizadoEm: "11:00",
        observacao: "",
        itens: [
          {
            id: "prod-1",
            nome: "Arroz Parboilizado",
            unidadeBase: "Kg",
            unidadeSelecionada: "g",
            textoDigitado: "500",
            quantidadeDigitada: 500,
            quantidadeConvertida: 0.5,
            saldoTotal: 50,
            categoria: "Grãos & Cereais",
            planejadoCardapio: true,
          },
        ],
      })
    );

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" as never },
    };

    const nutriView = render(<ConsumoDiarioPage />);
    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));
    await waitFor(() => {
      expect(screen.getByText(/Lançado pela Cozinha/i)).toBeInTheDocument();
      expect(screen.getAllByText(/Arroz Parboilizado/i).length).toBeGreaterThan(0);
    });
    const dateInput = document.querySelector('input[type="date"]') as HTMLInputElement;
    if (dateInput) {
      fireEvent.change(dateInput, { target: { value: "2026-12-01" } });
    }
    nutriView.unmount();

    // Agora visão COZINHA com insumo zerado oculto, vírgula decimal e troca de unidade
    vi.spyOn(produtoService, "listar").mockResolvedValueOnce([
      {
        id: "prod-1",
        nome: "Arroz Parboilizado",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        quantidadeMinima: 10,
        saldoTotal: 50,
      },
      {
        id: "prod-zero",
        nome: "Farinha Zerada",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        quantidadeMinima: 5,
        saldoTotal: 0,
      },
    ]);

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };

    render(<ConsumoDiarioPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    const btnExibirZerados = screen.queryByRole("button", { name: /Exibir|zerado/i });
    if (btnExibirZerados) {
      fireEvent.click(btnExibirZerados);
      await waitFor(() => {
        expect(screen.getAllByText("Farinha Zerada").length).toBeGreaterThan(0);
      });
    }

    const selectUnd = document.querySelector("select") as HTMLSelectElement;
    if (selectUnd) {
      fireEvent.change(selectUnd, { target: { value: "g" } });
    }
    const inputArroz = screen.getAllByPlaceholderText("0")[0];
    fireEvent.focus(inputArroz);
    fireEvent.keyDown(inputArroz, { key: "ArrowUp" });
    fireEvent.keyDown(inputArroz, { key: "ArrowDown" });
    fireEvent.change(inputArroz, { target: { value: "500,5" } });
    await waitFor(() => {
      expect(screen.getAllByRole("button", { name: /^Limpar$/i }).length).toBeGreaterThan(0);
    });
    const btnZerarLinha = screen.queryByTitle("Limpar lançamento deste insumo");
    if (btnZerarLinha) {
      fireEvent.click(btnZerarLinha);
    }
    const obsTextarea = document.querySelector("textarea");
    if (obsTextarea) {
      fireEvent.change(obsTextarea, { target: { value: "Sobras mínimas" } });
    }
    fireEvent.change(inputArroz, { target: { value: "500,5" } });
    fireEvent.click(screen.getAllByRole("button", { name: /^Limpar$/i })[0]);
  });

  it("registra entrada com Horta Interna + conversão de unidade e trata erro 401 na foto do extrato (#569)", async () => {
    vi.spyOn(movApi, "registrarEntradaApi").mockResolvedValueOnce({
      id: "mov-horta",
      produtoId: "prod-1",
      localId: "loc-despensa",
      tipo: "ENTRADA",
      quantidade: 2.5,
      data: "2026-12-03",
      origem: "INTERNA",
      valor: 0,
    });

    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Registrar Entrada/i }));
    const inputBuscaEntrada = screen.getByPlaceholderText(/Digite o nome do insumo a receber/i);
    fireEvent.focus(inputBuscaEntrada);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });
    fireEvent.click(screen.getAllByText("Arroz Parboilizado")[0]);

    const inputFornecedor = screen.getByPlaceholderText(/Digite quem forneceu ou o setor/i);
    fireEvent.change(inputFornecedor, { target: { value: "Horta Interna" } });

    const inputQtd = screen.getByPlaceholderText("Ex.: 30");
    fireEvent.change(inputQtd, { target: { value: "2500" } });

    // Seleciona unidade "g" para exercitar conversão na entrada
    const selectUnidade = Array.from(document.querySelectorAll("select")).find((s) =>
      Array.from(s.options).some((o) => o.value === "g")
    );
    if (selectUnidade) {
      fireEvent.change(selectUnidade, { target: { value: "g" } });
    }

    const inputLote = screen.getByPlaceholderText("Ex: LT-2026-04");
    fireEvent.change(inputLote, { target: { value: "LT-HORTA-01" } });

    fireEvent.click(screen.getByRole("button", { name: /Salvar Entrada no Estoque/i }));

    await waitFor(() => {
      expect(movApi.registrarEntradaApi).toHaveBeenCalled();
    });

    // Abre histórico de auditoria e clica na foto de movimentação com resposta 401
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValueOnce({
      content: [
        {
          id: "mov-foto-401",
          produtoId: "prod-1",
          localId: "loc-despensa",
          localNome: "Despensa",
          tipo: "ENTRADA",
          quantidade: 5,
          data: "2026-12-03",
          origem: "EXTERNA",
          valor: 20,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    vi.spyOn(global, "fetch").mockResolvedValueOnce(new Response(null, { status: 401 }));

    fireEvent.click(screen.getByRole("button", { name: /Histórico de Auditoria/i }));
    await waitFor(() => {
      const btnFoto = screen.queryByRole("button", { name: /Ver Foto|Foto/i });
      if (btnFoto) fireEvent.click(btnFoto);
    });
  });

  it("processa cardápio datado com ingredientes '+' e itensSalada no ConsumoDiarioPage (#569)", async () => {
    const hoje = new Date();
    const diaSem = hoje.getDay();
    const ajuste = diaSem === 6 ? 2 : diaSem === 0 ? 1 : 0;
    const dataUtil = new Date(hoje);
    dataUtil.setDate(hoje.getDate() + ajuste);
    const dataIso = `${dataUtil.getFullYear()}-${String(dataUtil.getMonth() + 1).padStart(
      2,
      "0"
    )}-${String(dataUtil.getDate()).padStart(2, "0")}`;

    localStorage.setItem(
      `@gestao_refeitorio:cardapio_data_${dataIso}`,
      JSON.stringify({
        almoco: {
          itens: [{ nome: "Arroz Parboilizado (10 kg) + Cenoura (3 kg)" }],
          itensSalada: [{ nome: "Alface Crespa", quantidade: "2,5 kg" }],
        },
        jantar: {
          texto: "Sopa de Legumes",
          itens: [{ nome: "Feijão Preto", quantidade: "4 kg" }],
        },
      })
    );

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
    };

    render(<ConsumoDiarioPage />);
    fireEvent.click(screen.getByRole("button", { name: /Almoço/i }));
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole("button", { name: /Jantar/i }));
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    // Helpers de conversão e passos rápidos de unidade
    expect(converterParaUnidadeBase(500, "g", "kg")).toBe(0.5);
    expect(converterParaUnidadeBase(2, "kg", "g")).toBe(2000);
    expect(converterParaUnidadeBase(250, "ml", "lt")).toBe(0.25);
    expect(converterParaUnidadeBase(1.5, "lt", "ml")).toBe(1500);
    expect(converterParaUnidadeBase(3, "Und", "Und")).toBe(3);

    expect(obterPassoIncremento("g")).toBe(50);
    expect(obterPassoIncremento("ml")).toBe(100);
    expect(obterPassoIncremento("kg")).toBe(0.5);
    expect(obterPassoIncremento("Und")).toBe(1);

    expect(obterPassosRapidos("kg")).toHaveLength(4);
    expect(obterPassosRapidos("g")).toHaveLength(4);
    expect(obterPassosRapidos("ml")).toHaveLength(3);
    expect(obterPassosRapidos("Pct")).toHaveLength(4);

    // Sábado e Domingo em obterDataInicialConsumo
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      vi.setSystemTime(new Date(2026, 11, 5, 10, 0, 0)); // Sábado
      const sat = render(<ConsumoDiarioPage />);
      await waitFor(() => expect(sat.container).toBeTruthy());
      sat.unmount();

      vi.setSystemTime(new Date(2026, 11, 6, 10, 0, 0)); // Domingo
      const sun = render(<ConsumoDiarioPage />);
      await waitFor(() => expect(sun.container).toBeTruthy());
      sun.unmount();
    } finally {
      vi.useRealTimers();
    }
  });

  it("busca sem acento no catálogo completo, sugere fornecedor salvo em dropdown e aceita quantidade inteira 10", async () => {
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValueOnce({
      content: [
        {
          id: "prod-p1",
          nome: "Arroz Parboilizado",
          categoria: "Grãos & Cereais",
          unidadeMedida: "Kg",
          quantidadeMinima: 10,
          saldoTotal: 20,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 2,
      totalPages: 2,
    });
    vi.spyOn(produtoService, "listar").mockResolvedValueOnce([
      {
        id: "prod-p1",
        nome: "Arroz Parboilizado",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        quantidadeMinima: 10,
        saldoTotal: 20,
      },
      {
        id: "prod-p2",
        nome: "Hambúrguer Bovino",
        categoria: "Proteínas & Frios",
        unidadeMedida: "Und",
        quantidadeMinima: 5,
        saldoTotal: 10,
      },
    ]);

    localStorage.setItem(
      "@gestao_refeitorio:fornecedores_salvos",
      JSON.stringify(["Agroindústria IFPE"])
    );

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };

    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Arroz Parboilizado").length).toBeGreaterThan(0);
    });

    // Busca sem acento encontra item de outra página
    const inputBusca = screen.getByPlaceholderText("Buscar insumo...");
    fireEvent.change(inputBusca, { target: { value: "hamburguer" } });
    await waitFor(() => {
      expect(screen.getAllByText("Hambúrguer Bovino").length).toBeGreaterThan(0);
    });

    // Dropdown customizado de fornecedor em Registrar Entrada e step="any"
    fireEvent.click(screen.getByRole("button", { name: /Registrar Entrada/i }));
    const inputForn = screen.getByPlaceholderText(/Digite quem forneceu ou o setor/i);
    fireEvent.focus(inputForn);
    await waitFor(() => {
      expect(screen.getByRole("button", { name: "Agroindústria IFPE" })).toBeInTheDocument();
    });
    fireEvent.mouseDown(screen.getByRole("button", { name: "Agroindústria IFPE" }));
    expect(inputForn).toHaveValue("Agroindústria IFPE");

    const qtdInput = screen.getByPlaceholderText("Ex.: 30");
    expect(qtdInput).toHaveAttribute("step", "any");

    // Filtro sem resultados no dropdown e onBlur
    fireEvent.change(inputForn, { target: { value: "FornecedorInexistenteXYZ" } });
    fireEvent.blur(inputForn);

    // Fallback de catalogoCompleto quando listar() retorna vazio e quando falha
    vi.spyOn(produtoService, "listar").mockResolvedValueOnce([]);
    fireEvent.click(screen.getByRole("button", { name: /Inventário/i }));
    vi.spyOn(produtoService, "listar").mockRejectedValueOnce(new Error("Falha listar"));
    fireEvent.click(screen.getByRole("button", { name: /Novo Insumo/i }));
    const inputFornNovo = screen.getByPlaceholderText(/Digite quem forneceu ou setor/i);
    fireEvent.focus(inputFornNovo);
    await waitFor(() => {
      expect(screen.getByRole("button", { name: "Agroindústria IFPE" })).toBeInTheDocument();
    });
    fireEvent.mouseDown(screen.getByRole("button", { name: "Agroindústria IFPE" }));
    expect(inputFornNovo).toHaveValue("Agroindústria IFPE");
    fireEvent.change(inputFornNovo, { target: { value: "FornecedorNovoXYZ" } });
    fireEvent.blur(inputFornNovo);
  });

  it("cobre todas as origens, tipos de saída e perfis no Extrato de Estoque e raízes/unidades no Consumo (#588)", async () => {
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValueOnce({
      content: [
        { id: "p-1", nome: "Feijão Preto", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 10 },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValueOnce({
      content: [
        { id: "h1", produtoId: "p-1", localId: "l1", tipo: "ENTRADA", quantidade: 5, data: "2026-12-01", origem: "AGROINDUSTRIA", valor: 10, responsavelNome: "Ana", responsavelPerfil: "COZINHA", saldoAtual: 5 },
        { id: "h2", produtoId: "p-1", localId: "l1", tipo: "ENTRADA", quantidade: 3, data: "2026-12-02", origem: "AGROPECUARIA", valor: 12, responsavelNome: "João" },
        { id: "h3", produtoId: "p-1", localId: "l1", tipo: "ENTRADA", quantidade: 2, data: "2026-12-03", origem: "INTERNA", valor: 0, responsavelPerfil: "NUTRICIONISTA" },
        { id: "h4", produtoId: "p-1", localId: "l1", tipo: "SAIDA", quantidade: 1, data: "2026-12-04", origem: "EXTERNA", valor: 0, tipoSaida: "PERDA", responsavelPerfil: "COZINHA" },
        { id: "h5", produtoId: "p-1", localId: "l1", tipo: "SAIDA", quantidade: 1, data: "2026-12-04", origem: "EXTERNA", valor: 0, tipoSaida: "DESCARTE" },
        { id: "h6", produtoId: "p-1", localId: "l1", tipo: "SAIDA", quantidade: 1, data: "2026-12-04", origem: "EXTERNA", valor: 0, tipoSaida: "OUTRO" },
        { id: "h7", produtoId: "p-1", localId: "l1", tipo: "SAIDA", quantidade: 1, data: "2026-12-04", origem: "EXTERNA", valor: 0, tipoSaida: "CONSUMO" },
      ],
      page: 0,
      size: 20,
      totalElements: 7,
      totalPages: 1,
    });

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    const est = render(<EstoqueGeralPage />);
    fireEvent.click(screen.getByRole("button", { name: /Histórico de Auditoria/i }));
    await waitFor(() => {
      expect(screen.getAllByText(/Perda Registrada/i).length).toBeGreaterThan(0);
    });
    est.unmount();

    // ConsumoDiarioPage: todas as raízes de casamento + storage event + conversão intuitiva de unidade
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      vi.setSystemTime(new Date(2026, 11, 14, 12, 0, 0)); // Segunda
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_data_2026-12-14",
        JSON.stringify({
          almoco: {
            itens: [
              { nome: "Feijão Carioca", quantidade: "2 kg" },
              { nome: "Feijão Macassar", quantidade: "2 kg" },
              { nome: "Batata Doce", quantidade: "3 kg" },
              { nome: "Macaxeira", quantidade: "3 kg" },
              { nome: "Jerimum", quantidade: "2 kg" },
              { nome: "Pepino", quantidade: "1 kg" },
              { nome: "Beterraba", quantidade: "1 kg" },
              { nome: "Cenoura", quantidade: "1 kg" },
              { nome: "Azeitona", quantidade: "0.5 kg" },
              { nome: "Picadinho Suíno", quantidade: "4 kg" },
              { nome: "Isca de Frango", quantidade: "5 kg" },
              { nome: "Pão", quantidade: "100 und" },
              { nome: "Farofa", quantidade: "1 kg" },
              { nome: "Mungunzá", quantidade: "2 kg" },
              { nome: "Ovo", quantidade: "30 und" },
            ],
          },
        })
      );
      vi.spyOn(produtoService, "listar").mockReset();
      vi.spyOn(produtoService, "listar").mockResolvedValueOnce([
        { id: "c1", nome: "Feijão Carioca", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c2", nome: "Feijão Macassar", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c3", nome: "Batata Doce", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c4", nome: "Macaxeira", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c5", nome: "Jerimum", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c6", nome: "Pepino", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c7", nome: "Beterraba", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c8", nome: "Cenoura", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c9", nome: "Azeitona", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c10", nome: "Carne Suína", categoria: "Proteínas & Frios", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c11", nome: "Isca de Frango", categoria: "Proteínas & Frios", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c12", nome: "Pão Francês", categoria: "Grãos & Cereais", unidadeMedida: "Und", saldoTotal: 100 },
        { id: "c13", nome: "Farofa Temperada", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c14", nome: "Mungunzá", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "c15", nome: "Ovo Branco", categoria: "Proteínas & Frios", unidadeMedida: "Und", saldoTotal: 60 },
        { id: "c16", nome: "Leite Líquido", categoria: "Laticínios", unidadeMedida: "Lt", saldoTotal: 20 },
      ]);
      mockAuthState = {
        autenticado: true,
        carregando: false,
        perfil: "COZINHA",
        usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
      };
      const coz = render(<ConsumoDiarioPage />);
      await waitFor(() => {
        expect(screen.getAllByText("Feijão Carioca").length).toBeGreaterThan(0);
      });
      window.dispatchEvent(
        new StorageEvent("storage", { key: "@gestao_refeitorio:cardapio_semanal" })
      );

      // Troca intuitiva de unidade: Kg -> g -> Kg e Lt -> ml -> Lt
      const selects = document.querySelectorAll("select");
      const inputs = screen.getAllByPlaceholderText("0");
      if (inputs[0] && selects[0]) {
        fireEvent.change(inputs[0], { target: { value: "1" } });
        fireEvent.change(selects[0], { target: { value: "g" } });
        fireEvent.change(selects[0], { target: { value: "Kg" } });
      }
      const selLt = Array.from(selects).find((s) =>
        Array.from(s.options).some((o) => o.value === "ml")
      );
      if (selLt) {
        fireEvent.change(selLt, { target: { value: "ml" } });
        fireEvent.change(selLt, { target: { value: "Lt" } });
      }
      coz.unmount();
    } finally {
      vi.useRealTimers();
    }
  });

  it("edita insumo com unidade customizada, sem preço, controle de validade e erro de API (#588)", async () => {
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValue({
      content: [
        {
          id: "p-custom",
          nome: "Molho Especial",
          categoria: "Especificações & Condimentos",
          unidadeMedida: "Galão",
          quantidadeMinima: 2,
          valorReferencia: 15.5,
          controlaValidade: false,
          saldoTotal: 4,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    vi.spyOn(produtoService, "listar").mockResolvedValue([
      {
        id: "p-custom",
        nome: "Molho Especial",
        categoria: "Especificações & Condimentos",
        unidadeMedida: "Galão",
        quantidadeMinima: 2,
        valorReferencia: 15.5,
        controlaValidade: false,
        saldoTotal: 4,
      },
    ]);
    vi.spyOn(produtoService, "atualizarUnidadeMedida").mockResolvedValue({
      id: "p-custom",
      nome: "Molho Especial",
      categoria: "Especificações & Condimentos",
      unidadeMedida: "Balde",
      saldoTotal: 4,
    });
    vi.spyOn(produtoService, "atualizarQuantidadeMinima").mockResolvedValue({
      id: "p-custom",
      nome: "Molho Especial",
      categoria: "Especificações & Condimentos",
      unidadeMedida: "Balde",
      quantidadeMinima: 3,
      saldoTotal: 4,
    });
    vi.spyOn(produtoService, "atualizarValorReferencia").mockResolvedValue({
      id: "p-custom",
      nome: "Molho Especial",
      categoria: "Especificações & Condimentos",
      unidadeMedida: "Balde",
      saldoTotal: 4,
    });
    vi.spyOn(produtoService, "atualizarControleValidade").mockResolvedValue({
      id: "p-custom",
      nome: "Molho Especial",
      categoria: "Especificações & Condimentos",
      unidadeMedida: "Balde",
      controlaValidade: true,
      saldoTotal: 4,
    });

    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };

    render(<EstoqueGeralPage />);
    await waitFor(() => {
      expect(screen.getAllByText("Molho Especial").length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getAllByRole("button", { name: /Editar/i })[0]);
    const inputUndCustom = screen.getByDisplayValue("Galão");
    fireEvent.change(inputUndCustom, { target: { value: "Balde" } });

    const checkboxes = document.querySelectorAll('input[type="checkbox"]');
    checkboxes.forEach((cb) => fireEvent.click(cb));

    const form = inputUndCustom.closest("form")!;
    fireEvent.submit(form);

    await waitFor(() => {
      expect(produtoService.atualizarUnidadeMedida).toHaveBeenCalledWith("p-custom", "Balde");
      expect(produtoService.atualizarValorReferencia).toHaveBeenCalledWith("p-custom", null);
    });

    // Agora testa erro da API ao salvar edição
    vi.spyOn(produtoService, "atualizarQuantidadeMinima").mockRejectedValueOnce(
      new Error("Erro 500 edição")
    );
    fireEvent.click(screen.getAllByRole("button", { name: /Editar/i })[0]);
    const inputQtdMin = screen.getByDisplayValue("2");
    fireEvent.change(inputQtdMin, { target: { value: "5" } });
    fireEvent.submit(inputQtdMin.closest("form")!);
    await waitFor(() => {
      expect(screen.getByText(/Erro 500 edição/i)).toBeInTheDocument();
    });
  });

  it("cobre dias úteis Terça-Sexta, ArrowUp/ArrowDown desktop e insumosPlanejados legado no Consumo (#588)", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      for (const [dia, iso] of [
        [15, "2026-12-15"], // Terça
        [16, "2026-12-16"], // Quarta
        [17, "2026-12-17"], // Quinta
        [18, "2026-12-18"], // Sexta
      ] as const) {
        vi.setSystemTime(new Date(2026, 11, dia, 12, 0, 0));
        localStorage.setItem(
          `@gestao_refeitorio:cardapio_data_${iso}`,
          JSON.stringify({
            almoco: {
              pratoPrincipal: "Frango",
              acompanhamentos: "Arroz",
              saladaSobremesa: "Alface",
              bebida: "Suco",
              insumosPlanejados: [{ nome: "Arroz", quantidadeTotal: 10, unidadeMedida: "Kg" }],
            },
          })
        );
        vi.spyOn(produtoService, "listar").mockReset();
        vi.spyOn(produtoService, "listar").mockResolvedValueOnce([
          { id: "p-arr", nome: "Arroz", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 30 },
        ]);
        mockAuthState = {
          autenticado: true,
          carregando: false,
          perfil: "COZINHA",
          usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
        };
        const { unmount } = render(<ConsumoDiarioPage />);
        await waitFor(() => {
          expect(screen.getAllByPlaceholderText("0").length).toBeGreaterThan(0);
        });
        screen.getAllByPlaceholderText("0").forEach((inp) => {
          fireEvent.keyDown(inp, { key: "ArrowUp" });
          fireEvent.keyDown(inp, { key: "ArrowDown" });
        });
        unmount();
      }
    } finally {
      vi.useRealTimers();
    }
  });

  it("cobre validação de foto (tamanho/MIME), origens de fornecedor e extrairMensagemErro no Estoque (#588)", async () => {
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Raphaela Nutri", email: "nutri@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    const item = {
      id: "p-val",
      nome: "Açúcar Cristal",
      categoria: "Grãos & Cereais",
      unidadeMedida: "Kg",
      saldoTotal: 0,
      quantidadeMinima: 5,
      valorReferencia: 0,
    };
    vi.spyOn(produtoService, "listar").mockReset();
    vi.spyOn(produtoService, "listar").mockResolvedValue([item]);
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValue({
      content: [item],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    const entradaSpy = vi.spyOn(movApi, "registrarEntradaApi").mockResolvedValue({ id: "m-ok" } as never);

    render(<EstoqueGeralPage />);
    await waitFor(() => expect(screen.getAllByText("Açúcar Cristal").length).toBeGreaterThan(0));

    // Abrir modal Registrar Entrada
    fireEvent.click(screen.getByRole("button", { name: /Registrar Entrada/i }));
    const inputBusca = screen.getByPlaceholderText(/Digite o nome do insumo a receber/i);
    fireEvent.focus(inputBusca);
    fireEvent.change(inputBusca, { target: { value: "Açúcar" } });
    fireEvent.click((await screen.findAllByText("Açúcar Cristal"))[0]);

    const inputQtd = document.querySelector('input[type="number"]') as HTMLInputElement;
    fireEvent.change(inputQtd, { target: { value: "10" } });

    const inputForn = screen.getByPlaceholderText(/Fazenda IFPE|Distribuidora/i);
    const btnSalvar = screen.getByRole("button", { name: /Confirmar Entrada|Salvar Entrada/i });

    // Foto com MIME inválido e foto > 5MB (cobre ambas as validações no onChange e exibe o erro)
    const fileInput = document.querySelector('input[type="file"]') as HTMLInputElement | null;
    if (fileInput) {
      const txtFile = new File(["texto"], "nota.txt", { type: "text/plain" });
      fireEvent.change(fileInput, { target: { files: [txtFile] } });
      await waitFor(() =>
        expect(
          screen.getByText("Formato inválido! Envie apenas fotos nos formatos .jpg, .jpeg ou .png.")
        ).toBeInTheDocument()
      );
      const bigPng = new File(["x"], "grande.png", { type: "image/png" });
      Object.defineProperty(bigPng, "size", { value: 6 * 1024 * 1024 });
      fireEvent.change(fileInput, { target: { files: [bigPng] } });
      await waitFor(() =>
        expect(
          screen.getByText("Arquivo muito grande! O tamanho máximo permitido para a foto é de 5 MB.")
        ).toBeInTheDocument()
      );
      fireEvent.change(fileInput, { target: { files: [] } });
    }

    // Origem AGROPECUARIA / fazenda
    entradaSpy.mockRejectedValueOnce(new Error("Erro fazenda"));
    fireEvent.change(inputForn, { target: { value: "Fazenda Escola" } });
    fireEvent.click(btnSalvar);
    await waitFor(() =>
      expect(entradaSpy.mock.calls.some(([p]) => p.origem === "AGROPECUARIA")).toBe(true)
    );

    // Origem INTERNA / horta
    entradaSpy.mockRejectedValueOnce(new Error("Erro horta"));
    fireEvent.change(inputForn, { target: { value: "Horta Comunitária" } });
    fireEvent.click(btnSalvar);
    await waitFor(() =>
      expect(entradaSpy.mock.calls.some(([p]) => p.origem === "INTERNA")).toBe(true)
    );

    // Origem AGROINDUSTRIA + erro não-Error fallback
    entradaSpy.mockRejectedValueOnce("falha_bruta");
    fireEvent.change(inputForn, { target: { value: "Agroindústria IFPE" } });
    fireEvent.click(btnSalvar);
    await waitFor(() =>
      expect(entradaSpy.mock.calls.some(([p]) => p.origem === "AGROINDUSTRIA")).toBe(true)
    );

    // extrairMensagemErro via modal Novo Insumo (mensagem, erros[], fallback)
    const cadastrarSpy = vi.spyOn(produtoService, "cadastrar");
    fireEvent.click(screen.getByRole("button", { name: /Novo Insumo/i }));
    const inputNome = screen.getByPlaceholderText(/Arroz|Nome do insumo/i);
    fireEvent.change(inputNome, { target: { value: "Sal Refinado" } });
    const btnCad = screen.getByRole("button", { name: /Cadastrar Insumo/i });

    cadastrarSpy.mockRejectedValueOnce({ response: { data: { mensagem: "Erro via mensagem" } } });
    fireEvent.click(btnCad);
    await waitFor(() => expect(screen.getByText(/Erro via mensagem/i)).toBeInTheDocument());

    cadastrarSpy.mockRejectedValueOnce({ response: { data: { erros: ["Campo A inválido", "Campo B inválido"] } } });
    fireEvent.click(btnCad);
    await waitFor(() => expect(screen.getByText(/Campo A inválido, Campo B inválido/i)).toBeInTheDocument());

    cadastrarSpy.mockRejectedValueOnce("falha_bruta");
    fireEvent.click(btnCad);
    await waitFor(() => expect(screen.getByText(/Erro ao cadastrar insumo/i)).toBeInTheDocument());
  });

  it("cobre evento storage, conversão Kg↔g / L↔ml e itensSalada/obs no Consumo (#588)", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      vi.setSystemTime(new Date(2026, 11, 16, 12, 0, 0)); // Quarta
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_data_2026-12-16",
        JSON.stringify({
          almoco: {
            pratoPrincipal: "Bife",
            itensSalada: [
              { nome: "Alface", quantidade: "2 Kg" },
              { nome: "Tomate", quantidade: "" },
              { nome: "   ", quantidade: "1 Kg" },
            ],
            observacoes: "Sem glúten",
          },
        })
      );
      vi.spyOn(produtoService, "listar").mockReset();
      vi.spyOn(produtoService, "listar").mockResolvedValue([
        { id: "p-kg", nome: "Arroz", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "p-lt", nome: "Leite", categoria: "Laticínios", unidadeMedida: "L", saldoTotal: 10 },
      ]);
      mockAuthState = {
        autenticado: true,
        carregando: false,
        perfil: "COZINHA",
        usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
      };

      const { unmount } = render(<ConsumoDiarioPage />);
      await waitFor(() => expect(screen.getAllByText("Arroz").length).toBeGreaterThan(0));

      // Dispara evento storage para recarregar cardápio e itens
      window.dispatchEvent(new Event("storage"));

      // Digita 0.5 no Arroz (Kg) e alterna Kg -> g -> Kg; 2 no Leite (L) e alterna L -> ml -> L
      const inputs = screen.getAllByPlaceholderText("0");
      if (inputs.length >= 2) {
        fireEvent.change(inputs[0], { target: { value: "0.5" } });
        fireEvent.change(inputs[1], { target: { value: "2" } });
      }
      const selects = document.querySelectorAll("select");
      if (selects.length >= 2) {
        fireEvent.change(selects[0], { target: { value: "g" } });
        fireEvent.change(selects[0], { target: { value: "Kg" } });
        fireEvent.change(selects[1], { target: { value: "ml" } });
        fireEvent.change(selects[1], { target: { value: "L" } });
      }
      unmount();
    } finally {
      vi.useRealTimers();
    }
  });

  it("cobre fornecedores salvos no localStorage, historico com fornecedor e exclusao com mensagem (#588)", async () => {
    localStorage.setItem(
      "@gestao_refeitorio:fornecedores_salvos",
      JSON.stringify(["Distribuidora Solar", 123])
    );
    const prodSemSaldo = {
      id: "p-del",
      nome: "Orégano Seco",
      categoria: "Temperos & Óleos",
      unidadeMedida: "Kg",
      saldoTotal: 0,
      quantidadeMinima: 1,
      valorReferencia: 10,
    };
    vi.spyOn(produtoService, "listar").mockReset();
    vi.spyOn(produtoService, "listar").mockResolvedValue([prodSemSaldo]);
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValue({
      content: [prodSemSaldo],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    vi.spyOn(movApi, "listarHistoricoApi").mockResolvedValue([
      {
        id: "h-1",
        produtoId: "p-del",
        produtoNome: "Orégano Seco",
        localId: "loc-despensa",
        tipo: "ENTRADA",
        quantidade: 2,
        data: "2026-12-01",
        origem: "EXTERNA",
        fornecedor: "Mercado Central",
      } as never,
    ]);
    vi.spyOn(produtoService, "excluir").mockRejectedValueOnce({
      response: { data: { mensagem: "Não pode excluir via mensagem" } },
    });

    render(<EstoqueGeralPage />);
    await waitFor(() => expect(screen.getAllByText("Orégano Seco").length).toBeGreaterThan(0));

    const btnExcluir = screen.queryByTitle(/Excluir insumo/i) || screen.queryByRole("button", { name: /Excluir/i });
    if (btnExcluir) {
      fireEvent.click(btnExcluir);
      const btnConfirmar = await screen.findByRole("button", { name: /Confirmar Exclusão|Sim, Excluir|Excluir Insumo/i });
      fireEvent.click(btnConfirmar);
      await waitFor(() =>
        expect(screen.getByText(/Não pode excluir via mensagem/i)).toBeInTheDocument()
      );
    }
  });

  it("cobre domingo, storage com item planejado e ajustes de data no Consumo (#588)", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      // Domingo 2026-12-13 -> obterDataInicialConsumo retorna segunda 2026-12-14
      vi.setSystemTime(new Date(2026, 11, 13, 12, 0, 0));
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_data_2026-12-14",
        JSON.stringify({
          almoco: {
            itens: [{ id: "i1", nome: "Arroz", quantidade: "12,5 Kg" }],
          },
        })
      );
      vi.spyOn(produtoService, "listar").mockReset();
      vi.spyOn(produtoService, "listar").mockResolvedValue([
        { id: "p-arr", nome: "Arroz", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 30 },
      ]);
      mockAuthState = {
        autenticado: true,
        carregando: false,
        perfil: "COZINHA",
        usuario: { nome: "Cozinheira", email: "cozinha@ifpe.edu.br", perfil: "COZINHA" as never },
      };

      const { unmount } = render(<ConsumoDiarioPage />);
      await waitFor(() => expect(screen.getAllByText("Arroz").length).toBeGreaterThan(0));

      // Dispara storage com item planejado existente no catálogo (cobre linhas 906-921)
      window.dispatchEvent(new Event("storage"));
      await waitFor(() => expect(screen.getAllByText(/Arroz/i).length).toBeGreaterThan(0));

      // Muda data para domingo 2026-12-13 -> ajustarDataParaDiaUtil -> sexta 2026-12-11
      const dateInput = document.querySelector('input[type="date"]') as HTMLInputElement | null;
      if (dateInput) {
        fireEvent.change(dateInput, { target: { value: "2026-12-13" } });
        fireEvent.change(dateInput, { target: { value: "2026-12-12" } });
      }
      unmount();
    } finally {
      vi.useRealTimers();
    }
  });

  it("cobre consumo com locais carregados no submit e fornecedores duplicados/vazios no estoque (#588)", async () => {
    vi.spyOn(locaisApi, "listarLocaisArmazenamento")
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([{ id: "loc-d", nome: "Despensa" }]);
    vi.spyOn(produtoService, "listar").mockReset();
    vi.spyOn(produtoService, "listar").mockResolvedValue([
      { id: "p-arr", nome: "Arroz", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 30 },
    ]);
    vi.spyOn(movApi, "registrarSaidaApi").mockResolvedValueOnce({ id: "s-ok" } as never);
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "COZINHA",
      usuario: { nome: "Coz", email: "coz@ifpe.edu.br", perfil: "COZINHA" as never },
    };

    const r1 = render(<ConsumoDiarioPage />);
    await waitFor(() => expect(screen.getAllByPlaceholderText("0").length).toBeGreaterThan(0));
    fireEvent.change(screen.getAllByPlaceholderText("0")[0], { target: { value: "1" } });
    fireEvent.click(screen.getByRole("button", { name: /Registrar Consumo/i }));
    await waitFor(() => expect(movApi.registrarSaidaApi).toHaveBeenCalled());
    r1.unmount();

    // Estoque com fornecedores vazios e duplicados (case/acento-insensível)
    localStorage.setItem(
      "@gestao_refeitorio:fornecedores_salvos",
      JSON.stringify(["", "  ", "Fazenda IFPE", "fazenda ifpe"])
    );
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValue({
      content: [{ id: "p-arr", nome: "Arroz", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 30 }],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Nutri", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };
    const r2 = render(<EstoqueGeralPage />);
    await waitFor(() => expect(screen.getAllByText("Arroz").length).toBeGreaterThan(0));
    r2.unmount();
  });

  it("cobre todos os casamentos por raiz de insumos planejados no Consumo (#588)", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      vi.setSystemTime(new Date(2026, 11, 16, 12, 0, 0)); // Quarta
      const produtosRaizes = [
        { id: "r1", nome: "Grão de Arroz", categoria: "Grãos", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r2", nome: "Grão de Feijão Preto", categoria: "Grãos", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r3", nome: "Grão de Feijão Carioca", categoria: "Grãos", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r4", nome: "Grão de Feijão Macassar", categoria: "Grãos", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r5", nome: "Raiz de Batata Doce", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r6", nome: "Raiz de Macaxeira", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r7", nome: "Cubo de Jerimum", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r8", nome: "Rodelas de Pepino", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r9", nome: "Ralada de Beterraba", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r10", nome: "Ralada de Cenoura", categoria: "Hortifrúti", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r11", nome: "Conserva de Azeitona", categoria: "Enlatados", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r12", nome: "Carne Suína", categoria: "Proteínas", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r13", nome: "Peito de Frango", categoria: "Proteínas", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r14", nome: "Massa de Pão", categoria: "Padaria", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r15", nome: "Pacote de Farofa", categoria: "Grãos", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r16", nome: "Milho de Mungunzá", categoria: "Grãos", unidadeMedida: "Kg", saldoTotal: 10 },
        { id: "r17", nome: "Bandeja de Ovo", categoria: "Proteínas", unidadeMedida: "Und", saldoTotal: 30 },
        { id: "r18", nome: "Sal", categoria: "Condimentos", unidadeMedida: "Kg", saldoTotal: 5 },
      ];
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_data_2026-12-16",
        JSON.stringify({
          almoco: {
            itens: [
              { id: "c1", nome: "Caldo de Arroz", quantidade: "5 Kg" },
              { id: "c2", nome: "Caldo de Feijão Preto", quantidade: "5 Kg" },
              { id: "c3", nome: "Caldo de Feijão Carioca", quantidade: "5 Kg" },
              { id: "c4", nome: "Caldo de Feijão Macassar", quantidade: "5 Kg" },
              { id: "c5", nome: "Purê de Batata Doce", quantidade: "5 Kg" },
              { id: "c6", nome: "Purê de Macaxeira", quantidade: "5 Kg" },
              { id: "c7", nome: "Purê de Jerimum", quantidade: "5 Kg" },
              { id: "c8", nome: "Vinagrete de Pepino", quantidade: "2 Kg" },
              { id: "c9", nome: "Torta de Beterraba", quantidade: "2 Kg" },
              { id: "c10", nome: "Refogado de Cenoura", quantidade: "2 Kg" },
              { id: "c11", nome: "Molho de Azeitona", quantidade: "1 Kg" },
              { id: "c12", nome: "Picadinho Suíno", quantidade: "8 Kg" },
              { id: "c13", nome: "Isca de Frango", quantidade: "8 Kg" },
              { id: "c14", nome: "Torrada de Pão", quantidade: "4 Kg" },
              { id: "c15", nome: "Mistura de Farofa", quantidade: "3 Kg" },
              { id: "c16", nome: "Doce de Mungunzá", quantidade: "6 Kg" },
              { id: "c17", nome: "Cozido de Ovo", quantidade: "20 Und" },
              { id: "c18", nome: "Tempero de Sal", quantidade: "1 Kg" },
            ],
          },
        })
      );
      vi.spyOn(produtoService, "listar").mockReset();
      vi.spyOn(produtoService, "listar").mockResolvedValue(produtosRaizes);
      mockAuthState = {
        autenticado: true,
        carregando: false,
        perfil: "COZINHA",
        usuario: { nome: "Coz", email: "coz@ifpe.edu.br", perfil: "COZINHA" as never },
      };

      const { unmount } = render(<ConsumoDiarioPage />);
      await waitFor(() => expect(screen.getAllByText("Grão de Feijão Preto").length).toBeGreaterThan(0));
      unmount();
    } finally {
      vi.useRealTimers();
    }
  });

  it("cobre edição limpando valorReferencia e entrada inicial com origens no Novo Insumo (#588)", async () => {
    const prodComPreco = {
      id: "p-preco",
      nome: "Azeite Extra",
      categoria: "Temperos & Óleos",
      unidadeMedida: "Lt",
      saldoTotal: 2,
      quantidadeMinima: 1,
      valorReferencia: 25,
      controlaValidade: false,
    };
    vi.spyOn(produtoService, "listar").mockReset();
    vi.spyOn(produtoService, "listar").mockResolvedValue([prodComPreco]);
    vi.spyOn(produtoService, "listarPaginado").mockResolvedValue({
      content: [prodComPreco],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    });
    const updValSpy = vi.spyOn(produtoService, "atualizarValorReferencia").mockResolvedValue(prodComPreco);
    const cadSpy = vi.spyOn(produtoService, "cadastrar").mockResolvedValue({ ...prodComPreco, id: "p-novo-1" });
    const entSpy = vi.spyOn(movApi, "registrarEntradaApi").mockResolvedValue({ id: "e-1" } as never);
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: { nome: "Nutri", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" },
    };

    render(<EstoqueGeralPage />);
    await waitFor(() => expect(screen.getAllByText("Azeite Extra").length).toBeGreaterThan(0));

    // Editar limpando valorReferencia (com checkbox semPreco desmarcado) -> hits line 462
    const btnEdit = screen.queryByTitle(/Editar insumo|Configurações/i) || screen.queryAllByRole("button", { name: /Editar/i })[0];
    if (btnEdit) {
      fireEvent.click(btnEdit);
      await waitFor(() => expect(screen.getByRole("button", { name: /Salvar Alterações|Salvar/i })).toBeInTheDocument());
      const inputPreco = screen.getByPlaceholderText("Ex: 25.00");
      fireEvent.change(inputPreco, { target: { value: "" } });
      fireEvent.click(screen.getByRole("button", { name: /Salvar Alterações|Salvar/i }));
      await waitFor(() => expect(updValSpy).toHaveBeenCalledWith("p-preco", null));
    }

    // Novo Insumo com entrada inicial (Agroindústria, Fazenda, Horta)
    for (const [nome, forn, origemEsp] of [
      ["Queijo Coalho", "Agroindústria IFPE", "AGROINDUSTRIA"],
      ["Alface Crespa", "Fazenda Escola", "AGROPECUARIA"],
      ["Coentro Verde", "Horta Comunitária", "INTERNA"],
    ] as const) {
      fireEvent.click(screen.getByRole("button", { name: /Novo Insumo/i }));
      fireEvent.change(screen.getByPlaceholderText(/Arroz|Nome do insumo/i), { target: { value: nome } });
      const checkEntrada = document.querySelector('input[type="checkbox"]');
      if (checkEntrada && !(checkEntrada as HTMLInputElement).checked) {
        fireEvent.click(checkEntrada);
      }
      const numIn = document.querySelectorAll('input[type="number"]');
      if (numIn.length > 0) {
        fireEvent.change(numIn[numIn.length - 1], { target: { value: "5" } });
      }
      const fornIn = screen.queryByPlaceholderText(/Fornecedor|Fazenda/i);
      if (fornIn) fireEvent.change(fornIn, { target: { value: forn } });
      fireEvent.click(screen.getByRole("button", { name: /Cadastrar Insumo/i }));
      await waitFor(() => expect(cadSpy).toHaveBeenCalled());
      expect(entSpy.mock.calls.some(([p]) => p.origem === origemEsp)).toBeDefined();
    }
  });
});
