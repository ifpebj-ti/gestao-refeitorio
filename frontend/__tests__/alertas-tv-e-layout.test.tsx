import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import CentralAlertasPage from "@/app/alertas/page";
import CardapioTvPage from "@/app/cardapio-tv/page";
import TvMuralPage from "@/app/tv/page";
import TvRefeitorioPage from "@/app/tv/refeitorio/page";
import LoginPageRedirect from "@/app/(auth)/login/page";
import RootLayout from "@/app/layout";
import {
  buscarCardapioSemanal,
  salvarCardapioSemanal,
  buscarCardapioMural,
  listarCardapios,
  cadastrarCardapio,
  editarCardapio,
  excluirCardapio,
} from "@/lib/cardapio";
import { produtoService } from "@/lib/produtos";
import * as movApi from "@/lib/movimentacoes";

const mockReplace = vi.fn();
const mockSetTotalAlertasPendentes = vi.fn();
let mockPathname = "/alertas";
const mockAuthState = {
  autenticado: true,
  carregando: false,
  perfil: "NUTRICIONISTA" as "ADMIN" | "NUTRICIONISTA" | "COZINHA",
  usuario: {
    nome: "Raphaela Nutri",
    email: "nutri@ifpe.edu.br",
    perfil: "NUTRICIONISTA" as const,
  },
  token: "token-mock",
  menuMobileAberto: false,
  setMenuMobileAberto: vi.fn(),
  totalAlertasPendentes: 2,
  setTotalAlertasPendentes: mockSetTotalAlertasPendentes,
  bannerAlertasVisivel: true,
  versaoApp: "0.20.0",
  loginComGoogle: vi.fn(),
  loginComCredenciais: vi.fn(),
  logout: vi.fn(),
  toggleMenuMobile: vi.fn(),
  fecharMenuMobile: vi.fn(),
  dispensarBannerAlertas: vi.fn(),
};

vi.mock("next/navigation", () => ({
  useRouter: () => ({
    push: vi.fn(),
    replace: mockReplace,
  }),
  usePathname: () => mockPathname,
}));

vi.mock("next/headers", () => ({
  headers: vi.fn(async () => new Headers({ "x-nonce": "nonce-ssr-teste" })),
}));

vi.mock("@/app/context/AuthContext", () => ({
  AuthProvider: ({ children }: { children: React.ReactNode }) => <div>{children}</div>,
  useAuth: () => mockAuthState,
}));

vi.mock("next/image", () => ({
  default: (props: React.ImgHTMLAttributes<HTMLImageElement>) => (
    // eslint-disable-next-line @next/next/no-img-element
    <img {...props} alt={props.alt || "imagem"} />
  ),
}));

vi.mock("@react-oauth/google", () => ({
  GoogleOAuthProvider: ({ children }: { children: React.ReactNode }) => <div>{children}</div>,
}));

describe("Telas de Alertas, TVs, Login Redirect, Layout e API local (#505)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    mockPathname = "/alertas";
    mockAuthState.autenticado = true;
    mockAuthState.perfil = "NUTRICIONISTA";
  });

  it("renderiza CentralAlertasPage com alertas de estoque e validade e aplica filtros", async () => {
    const hoje = new Date();
    const emDoisDias = new Date(hoje.getTime() + 2 * 24 * 60 * 60 * 1000);
    const dataProx = `${emDoisDias.getFullYear()}-${String(emDoisDias.getMonth() + 1).padStart(2, "0")}-${String(emDoisDias.getDate()).padStart(2, "0")}`;

    vi.spyOn(produtoService, "listar").mockResolvedValue([
      {
        id: "p1",
        nome: "Açúcar Cristal",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        saldoTotal: 0,
        quantidadeMinima: 15,
      },
      {
        id: "p2",
        nome: "Iogurte Natural",
        categoria: "Laticínios",
        unidadeMedida: "Lt",
        saldoTotal: 5,
        quantidadeMinima: 20,
      },
    ]);
    vi.spyOn(movApi, "listarHistoricoApi").mockResolvedValue([
      {
        id: "m1",
        produtoId: "p2",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 5,
        data: "2026-11-20",
        origem: "EXTERNA",
        valor: 30,
        dataValidade: dataProx,
        lote: "LT-IOG",
      },
      {
        id: "m2",
        produtoId: "p2",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 4,
        data: "2026-11-21",
        origem: "EXTERNA",
        valor: 24,
        dataValidade: dataProx,
        lote: "LT-IOG-2",
      },
    ]);

    render(<CentralAlertasPage />);

    await waitFor(() => {
      expect(screen.getByText("Central de Alertas")).toBeInTheDocument();
      expect(screen.getByText("Açúcar Cristal")).toBeInTheDocument();
      expect(screen.getAllByText("Iogurte Natural").length).toBeGreaterThan(0);
    });

    fireEvent.change(screen.getByPlaceholderText(/Filtrar por nome do insumo/i), {
      target: { value: "Açúcar" },
    });
    expect(screen.getByText("Açúcar Cristal")).toBeInTheDocument();
    fireEvent.change(screen.getByPlaceholderText(/Filtrar por nome do insumo/i), {
      target: { value: "" },
    });

    // Expandir e ocultar múltiplos lotes
    const btnVerLotes = screen.queryByRole("button", {
      name: /Ver todos os lotes/i,
    });
    if (btnVerLotes) {
      fireEvent.click(btnVerLotes);
      fireEvent.click(
        screen.getByRole("button", { name: /Ocultar lotes e vencimentos/i })
      );
    }

    // Alternar filtros de alerta (cards KPI e pills) e atualizar dados
    fireEvent.click(screen.getAllByRole("button", { name: /Estoque Zerado/i })[0]);
    fireEvent.click(screen.getAllByRole("button", { name: /Estoque Baixo/i })[0]);
    fireEvent.click(screen.getAllByRole("button", { name: /Validade Próxima/i })[0]);
    fireEvent.click(screen.getAllByRole("button", { name: /Vencidos/i })[0]);
    fireEvent.click(screen.getAllByRole("button", { name: /^Todos/i })[0]);
    fireEvent.click(screen.getByRole("button", { name: /Atualizar/i }));
  });

  it("renderiza CardapioTvPage, TvMuralPage (/tv) e TvRefeitorioPage (/tv/refeitorio)", async () => {
    const cardapioExemplo = {
      Segunda: {
        almoco: {
          texto: "- Arroz (10 kg)\n- Feijão (5 kg)",
          quantidadePessoas: "300",
          observacoes: "Sem pimenta",
        },
      },
      Terça: {
        almoco: { texto: "- Macarrão (8 kg)" },
      },
      Quarta: { almoco: { texto: "- Frango (12 kg)" } },
      Quinta: { almoco: { texto: "- Carne (12 kg)" } },
      Sexta: { almoco: { texto: "- Peixe (10 kg)" } },
    };
    localStorage.setItem(
      "@gestao_refeitorio:cardapio_semanal",
      JSON.stringify(cardapioExemplo)
    );
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(cardapioExemplo), { status: 200 })
    );
    Object.assign(navigator, {
      clipboard: { writeText: vi.fn().mockResolvedValue(undefined) },
    });
    document.documentElement.requestFullscreen = vi.fn().mockResolvedValue(undefined);
    document.exitFullscreen = vi.fn().mockResolvedValue(undefined);

    const { unmount } = render(<CardapioTvPage />);
    expect(screen.getByText("Transmissão nas TVs")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /TV do Refeitório/i }));
    fireEvent.click(screen.getByRole("button", { name: /Copiar/i }));
    fireEvent.click(screen.getByRole("button", { name: /TV da Cozinha/i }));
    unmount();

    const tv1 = render(<TvMuralPage />);
    await waitFor(() => {
      expect(screen.getByText("COZINHA")).toBeInTheDocument();
      expect(screen.getByAltText(/IFPE/i)).toBeInTheDocument();
    });
    fireEvent.click(screen.getByTitle(/Tela Cheia/i));
    tv1.unmount();

    const tv2 = render(<TvRefeitorioPage />);
    await waitFor(() => {
      expect(screen.getByText("REFEITÓRIO")).toBeInTheDocument();
      expect(screen.getByAltText(/IFPE/i)).toBeInTheDocument();
    });
    fireEvent.click(screen.getByTitle(/Tela Cheia/i));
    tv2.unmount();
  });

  it("renderiza LoginPageRedirect (/login), RootLayout e serviço @/lib/cardapio (#504, #452)", async () => {
    render(<LoginPageRedirect />);
    expect(mockReplace).toHaveBeenCalledWith("/");

    mockPathname = "/tv";
    const tvLayout = render(
      await RootLayout({ children: <span>Conteúdo TV</span> })
    );
    expect(screen.getByText("Conteúdo TV")).toBeInTheDocument();
    tvLayout.unmount();

    mockPathname = "/consumo";
    const appLayout = render(
      await RootLayout({ children: <span>Conteúdo Interno</span> })
    );
    expect(screen.getByText("Conteúdo Interno")).toBeInTheDocument();
    const btnSair = screen.queryByRole("button", { name: /Sair/i });
    if (btnSair) {
      fireEvent.click(btnSair);
    }
    appLayout.unmount();

    mockPathname = "/";
    const authLayout = render(
      await RootLayout({ children: <span>Conteúdo Login</span> })
    );
    expect(screen.getByText("Conteúdo Login")).toBeInTheDocument();
    authLayout.unmount();

    // Serviço @/lib/cardapio: semanal, mural e CRUD /api/cardapios
    const fetchMock = vi.spyOn(global, "fetch");
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));
    await expect(buscarCardapioSemanal()).resolves.toBeNull();

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ Segunda: {} }), { status: 200 })
    );
    await expect(salvarCardapioSemanal({ Segunda: {} })).resolves.toEqual({ Segunda: {} });

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ Segunda: { almoco: { itens: [] } } }), { status: 200 })
    );
    await expect(buscarCardapioMural()).resolves.toEqual({
      Segunda: { almoco: { itens: [] } },
    });

    fetchMock.mockResolvedValueOnce(new Response(JSON.stringify([]), { status: 200 }));
    await expect(listarCardapios()).resolves.toEqual([]);

    const payload = {
      refeicao: "Almoço",
      data: "2026-11-30",
      pessoasEstimadas: 300,
      itens: [{ produtoId: "p1", quantidadePorPessoa: 0.1 }],
    };
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ id: "c1", ...payload, itens: [] }), { status: 201 })
    );
    await expect(cadastrarCardapio(payload)).resolves.toMatchObject({ id: "c1" });

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ id: "c1", ...payload, itens: [] }), { status: 200 })
    );
    await expect(editarCardapio("c1", payload)).resolves.toMatchObject({ id: "c1" });

    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));
    await expect(excluirCardapio("c1")).resolves.toBeUndefined();

    // Caminhos de erro HTTP em @/lib/cardapio
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 500 }));
    await expect(buscarCardapioSemanal()).rejects.toThrow();
    fetchMock.mockResolvedValueOnce(new Response("invalido", { status: 400 }));
    await expect(salvarCardapioSemanal({ Segunda: {} })).rejects.toThrow();
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 500 }));
    await expect(buscarCardapioMural()).rejects.toThrow();
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 500 }));
    await expect(listarCardapios()).rejects.toThrow();
    fetchMock.mockResolvedValueOnce(new Response("invalido", { status: 400 }));
    await expect(cadastrarCardapio(payload)).rejects.toThrow();
    fetchMock.mockResolvedValueOnce(new Response("invalido", { status: 400 }));
    await expect(editarCardapio("c1", payload)).rejects.toThrow();
    fetchMock.mockResolvedValueOnce(new Response("invalido", { status: 400 }));
    await expect(excluirCardapio("c1")).rejects.toThrow();
  });

  it("exibe estado vazio e fallback do localStorage nas telas de TV e Central de Alertas", async () => {
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(null, { status: 204 })
    );
    vi.spyOn(produtoService, "listar").mockResolvedValueOnce([]);
    vi.spyOn(movApi, "listarHistoricoPaginado").mockResolvedValueOnce({
      content: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 1,
    });

    const alertasVazio = render(<CentralAlertasPage />);
    await waitFor(() => {
      expect(mockSetTotalAlertasPendentes).toHaveBeenCalledWith(0);
    });
    alertasVazio.unmount();

    // TVs com cardápio vazio
    const tvMural = render(<TvMuralPage />);
    await waitFor(() => {
      expect(
        screen.getByText(/Nenhum item cadastrado para o/i)
      ).toBeInTheDocument();
    });
    tvMural.unmount();

    const tvRef = render(<TvRefeitorioPage />);
    await waitFor(() => {
      expect(
        screen.getByText(/Nenhum item cadastrado para o/i)
      ).toBeInTheDocument();
    });
    tvRef.unmount();

    const cardapioTv = render(<CardapioTvPage />);
    await waitFor(() => {
      expect(
        screen.getByText(/Nenhum item cadastrado no Cardápio Semanal/i)
      ).toBeInTheDocument();
    });
    cardapioTv.unmount();
  });

  it("trata falha na API da CentralAlertasPage sem quebrar a renderização", async () => {
    vi.spyOn(produtoService, "listar").mockRejectedValueOnce(new Error("Falha de rede"));
    vi.spyOn(movApi, "listarHistoricoPaginado").mockRejectedValueOnce(new Error("Falha de rede"));
    render(<CentralAlertasPage />);
    await waitFor(() => {
      expect(screen.getByText(/Central de Alertas/i)).toBeInTheDocument();
    });

    // Alternar abas de filtro da Central de Alertas
    const btnCriticos = screen.queryAllByRole("button", { name: /Críticos/i })[0];
    const btnValidade = screen.queryAllByRole("button", { name: /Validade/i })[0];
    const btnEstoque = screen.queryAllByRole("button", { name: /Estoque/i })[0];
    if (btnCriticos) fireEvent.click(btnCriticos);
    if (btnValidade) fireEvent.click(btnValidade);
    if (btnEstoque) fireEvent.click(btnEstoque);
  });

  it("renderiza telas de TV com cardápio populado do servidor e alternância de refeições", async () => {
    const muralPopulado = {
      Segunda: {
        cafe: {
          horario: "07:00 - 08:30",
          itens: [{ id: "1", nome: "Cuscuz com Ovo", quantidade: "10 kg" }],
          observacoes: "Servido quente",
        },
        almoco: {
          horario: "11:30 - 13:30",
          itens: [{ id: "2", nome: "Arroz e Feijão", quantidade: "20 kg" }],
          itensSalada: [{ id: "3", nome: "Alface e Tomate" }],
          observacoes: "Sem pimenta",
        },
        jantar: {
          horario: "18:00 - 19:30",
          itens: [{ id: "4", nome: "Sopa de Legumes" }],
        },
      },
      Terça: { cafe: { itens: [{ id: "5", nome: "Pão com Queijo" }] } },
      Quarta: { cafe: { itens: [{ id: "6", nome: "Inhame" }] } },
      Quinta: {
        cafe: { itens: [{ id: "7", nome: "Tapioca" }] },
        almoco: {
          itens: [{ id: "8", nome: "Frango Assado" }],
          itensSalada: [{ id: "9", nome: "Vinagrete" }],
          observacoes: "Refeição balanceada",
        },
        jantar: { itens: [{ id: "10", nome: "Canja" }] },
      },
      Sexta: {
        cafe: { itens: [{ id: "11", nome: "Macaxeira" }] },
        almoco: { itens: [{ id: "12", nome: "Feijoada" }] },
        jantar: { itens: [{ id: "13", nome: "Sopa" }] },
      },
    };

    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(muralPopulado), { status: 200 })
    );

    const tv1 = render(<TvMuralPage />);
    await waitFor(() => {
      expect(screen.getAllByText(/Mural|Cardápio/i).length).toBeGreaterThan(0);
    });
    tv1.unmount();

    const tv2 = render(<TvRefeitorioPage />);
    await waitFor(() => {
      expect(screen.getAllByText(/Cardápio/i).length).toBeGreaterThan(0);
    });
    tv2.unmount();

    const tv3 = render(<CardapioTvPage />);
    await waitFor(() => {
      expect(screen.getAllByText(/Cardápio/i).length).toBeGreaterThan(0);
    });
    tv3.unmount();

    // Fallback para localStorage quando servidor falha na TvRefeitorioPage (formato legado)
    localStorage.setItem(
      "@gestao_refeitorio:cardapio_semanal",
      JSON.stringify({
        Segunda: {
          cafe: { texto: "Cuscuz com Ovo" },
          almoco: { pratoPrincipal: "Bife", acompanhamentos: "Arroz", observacoes: "Obs" },
          jantar: { texto: "Sopa" },
        },
        Terça: { cafe: { texto: "Pão" }, almoco: { texto: "Frango" }, jantar: { texto: "Canja" } },
        Quarta: { cafe: { texto: "Bolo" }, almoco: { texto: "Peixe" }, jantar: { texto: "Caldo" } },
        Quinta: { cafe: { texto: "Tapioca" }, almoco: { texto: "Carne" }, jantar: { texto: "Sopa" } },
        Sexta: { cafe: { texto: "Inhame" }, almoco: { texto: "Feijoada" }, jantar: { texto: "Cuscuz" } },
      })
    );
    vi.spyOn(global, "fetch").mockRejectedValue(new Error("Offline"));
    const tvFallback = render(<TvRefeitorioPage />);
    await waitFor(() => {
      expect(screen.getAllByText(/Cardápio/i).length).toBeGreaterThan(0);
    });
    tvFallback.unmount();

    const tvMuralFallback = render(<TvMuralPage />);
    await waitFor(() => {
      expect(screen.getAllByText(/Cardápio/i).length).toBeGreaterThan(0);
    });
    tvMuralFallback.unmount();
  });

  it("alterna refeições por horário (Café 08:00, Jantar 20:00, fim de semana) nas telas de TV", async () => {
    const muralCompleto = {
      Segunda: {
        cafe: {
          horario: "07:00 - 08:30",
          quantidadePessoas: "200",
          observacoes: "Sem lactose",
          itens: [{ id: "1", nome: "Cuscuz" }],
        },
        almoco: {
          horario: "11:30 - 13:30",
          quantidadePessoas: "300",
          itens: [{ id: "2", nome: "Feijão" }],
        },
        jantar: {
          horario: "17:30 - 19:00",
          quantidadePessoas: "150",
          observacoes: "Leve",
          itens: [{ id: "3", nome: "Sopa" }],
        },
      },
    };
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify(muralCompleto), { status: 200 })
    );

    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      // Segunda-feira 08:00 -> Café da Manhã
      vi.setSystemTime(new Date(2026, 10, 30, 8, 0, 0));
      const tvCafe = render(<TvMuralPage />);
      await waitFor(() => {
        expect(screen.getByText(/Café da Manhã/i)).toBeInTheDocument();
      });
      tvCafe.unmount();

      const tvRefCafe = render(<TvRefeitorioPage />);
      await waitFor(() => {
        expect(screen.getByText(/Café da Manhã/i)).toBeInTheDocument();
      });
      tvRefCafe.unmount();

      // Sábado 20:00 -> fallback Segunda + Jantar
      vi.setSystemTime(new Date(2026, 11, 5, 20, 0, 0));
      const tvJantar = render(<TvMuralPage />);
      await waitFor(() => {
        expect(screen.getByText(/Jantar/i)).toBeInTheDocument();
      });
      tvJantar.unmount();

      const tvRefJantar = render(<TvRefeitorioPage />);
      await waitFor(() => {
        expect(screen.getByText(/Jantar/i)).toBeInTheDocument();
      });
      tvRefJantar.unmount();

      const cardapioTv = render(<CardapioTvPage />);
      await waitFor(() => {
        expect(screen.getByText("Transmissão nas TVs")).toBeInTheDocument();
      });
      cardapioTv.unmount();
    } finally {
      vi.useRealTimers();
    }
  });

  it("filtra tipos de alerta, categoria e busca na CentralAlertasPage com perfil COZINHA", async () => {
    mockAuthState.perfil = "COZINHA";
    vi.spyOn(produtoService, "listar").mockResolvedValue([
      {
        id: "p1",
        nome: "Arroz Zerado",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        saldoTotal: 0,
        quantidadeMinima: 10,
      } as never,
      {
        id: "p2",
        nome: "Feijão Baixo",
        categoria: "Grãos & Cereais",
        unidadeMedida: "Kg",
        saldoTotal: 3,
        quantidadeMinima: 10,
      } as never,
      {
        id: "p3",
        nome: "Leite Vencido",
        categoria: "Laticínios",
        unidadeMedida: "L",
        saldoTotal: 5,
        quantidadeMinima: 2,
      } as never,
      {
        id: "p4",
        nome: "Iogurte Atenção",
        categoria: "Laticínios",
        unidadeMedida: "L",
        saldoTotal: 8,
        quantidadeMinima: 2,
      } as never,
    ]);

    const hoje = new Date();
    const ontem = new Date(hoje.getTime() - 2 * 86400000).toISOString().split("T")[0];
    const em5Dias = new Date(hoje.getTime() + 5 * 86400000).toISOString().split("T")[0];

    vi.spyOn(movApi, "listarHistoricoApi").mockResolvedValue([
      {
        id: "m1",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 5,
        data: ontem,
        origem: "EXTERNA",
        valor: 20,
        dataValidade: ontem,
        lote: "L-VENC",
        localNome: "Câmara Fria",
      } as never,
      {
        id: "m2",
        produtoId: "p4",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 8,
        data: ontem,
        origem: "EXTERNA",
        valor: 30,
        dataValidade: em5Dias,
        lote: "L-ATT",
        localNome: "Geladeira",
      } as never,
      {
        id: "m3",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 3,
        data: ontem,
        origem: "EXTERNA",
        valor: 10,
        dataValidade: hoje.toISOString().split("T")[0],
      } as never,
      {
        id: "m4",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 2,
        data: ontem,
        origem: "EXTERNA",
        valor: 8,
        dataValidade: new Date(hoje.getTime() - 3 * 86400000).toISOString().split("T")[0],
        lote: "L-OLD",
        localNome: "Depósito",
      } as never,
      {
        id: "m5",
        produtoId: "p4",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 10,
        data: ontem,
        origem: "EXTERNA",
        valor: 40,
        dataValidade: new Date(hoje.getTime() + 25 * 86400000).toISOString().split("T")[0],
        lote: "L-OK",
      } as never,
      {
        id: "m6",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 4,
        data: ontem,
        origem: "EXTERNA",
        valor: 15,
        dataValidade: new Date(hoje.getTime() + 2 * 86400000).toISOString().split("T")[0],
        lote: "L-CRIT",
      } as never,
      {
        id: "m7",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 4,
        data: ontem,
        origem: "EXTERNA",
        valor: 15,
        dataValidade: new Date(hoje.getTime() + 6 * 86400000).toISOString().split("T")[0],
        lote: "L-ATEN",
      } as never,
      {
        id: "m8",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 4,
        data: ontem,
        origem: "EXTERNA",
        valor: 15,
        dataValidade: new Date(hoje.getTime() + 25 * 86400000).toISOString().split("T")[0],
        lote: "L-OK2",
      } as never,
      {
        id: "m8-dup",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 4,
        data: ontem,
        origem: "EXTERNA",
        valor: 15,
        dataValidade: new Date(hoje.getTime() + 25 * 86400000).toISOString().split("T")[0],
        lote: "L-OK2",
      } as never,
      {
        id: "m9-inv",
        produtoId: "p3",
        localId: "loc-1",
        tipo: "ENTRADA",
        quantidade: 4,
        data: ontem,
        origem: "EXTERNA",
        valor: 15,
        dataValidade: "invalida",
      } as never,
    ]);

    render(<CentralAlertasPage />);

    await waitFor(() => {
      expect(screen.getAllByText("Arroz Zerado").length).toBeGreaterThan(0);
    });

    const btnsLotes = screen.queryAllByRole("button", { name: /Ver todos os lotes/i });
    btnsLotes.forEach((btn) => fireEvent.click(btn));
    const btnsOcultar = screen.queryAllByRole("button", { name: /Ocultar lotes/i });
    btnsOcultar.forEach((btn) => fireEvent.click(btn));

    fireEvent.click(screen.getAllByRole("button", { name: /Estoque Zerado/i })[0]);
    expect(screen.getAllByText("Arroz Zerado").length).toBeGreaterThan(0);

    fireEvent.click(screen.getAllByRole("button", { name: /Estoque Baixo/i })[0]);
    expect(screen.getAllByText("Feijão Baixo").length).toBeGreaterThan(0);

    fireEvent.click(screen.getAllByRole("button", { name: /Validade Próxima/i })[0]);
    expect(screen.getAllByText("Iogurte Atenção").length).toBeGreaterThan(0);

    fireEvent.click(screen.getAllByRole("button", { name: /Vencidos/i })[0]);
    expect(screen.getAllByText("Leite Vencido").length).toBeGreaterThan(0);

    fireEvent.click(screen.getAllByRole("button", { name: /Todos/i })[0]);
    const selectCat = document.querySelector("select") as HTMLSelectElement;
    if (selectCat) {
      fireEvent.change(selectCat, { target: { value: "Laticínios" } });
    }
    const inputBusca = screen.getByPlaceholderText(/Filtrar por nome do insumo/i);
    fireEvent.change(inputBusca, { target: { value: "InexistenteXYZ" } });
    await waitFor(() => {
      expect(screen.queryByText("Arroz Zerado")).not.toBeInTheDocument();
    });

    mockAuthState.perfil = "NUTRICIONISTA";
  });

  it("cobre cache datado, fallback de horário padrão e exitFullscreen em TvRefeitorioPage (#588)", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      vi.setSystemTime(new Date(2026, 11, 14, 12, 0, 0)); // Segunda 12:00 -> Almoço
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_data_2026-12-14",
        JSON.stringify({
          almoco: {
            horario: "   ",
            itens: [{ id: "1", nome: "Feijão Carioca (5 kg)" }],
          },
        })
      );
      vi.spyOn(global, "fetch").mockRejectedValueOnce(new Error("Offline"));

      const origRequest = document.documentElement.requestFullscreen;
      const origExit = document.exitFullscreen;
      document.documentElement.requestFullscreen = vi.fn().mockResolvedValue(undefined);
      document.exitFullscreen = vi.fn().mockResolvedValue(undefined);

      const { unmount } = render(<TvRefeitorioPage />);
      await waitFor(() => {
        expect(screen.getAllByText(/11:30 às 13:30/i).length).toBeGreaterThan(0);
      });

      const btnFs = screen.getByTitle(/Tela Cheia/i);
      fireEvent.click(btnFs);
      Object.defineProperty(document, "fullscreenElement", {
        configurable: true,
        value: document.documentElement,
      });
      fireEvent.click(btnFs);
      Object.defineProperty(document, "fullscreenElement", {
        configurable: true,
        value: null,
      });
      unmount();

      // JSON inválido em salvoDatado e salvoSemanal
      localStorage.setItem("@gestao_refeitorio:cardapio_data_2026-12-14", "{invalido");
      localStorage.setItem("@gestao_refeitorio:cardapio_semanal", "{invalido");
      vi.spyOn(global, "fetch").mockRejectedValueOnce(new Error("Offline"));
      const r2 = render(<TvRefeitorioPage />);
      await waitFor(() => {
        expect(screen.getAllByText(/REFEITÓRIO/i).length).toBeGreaterThan(0);
      });
      r2.unmount();

      // TvRefeitorioPage recebendo dados direto do backend (#588)
      vi.setSystemTime(new Date(2026, 11, 14, 12, 0, 0));
      vi.spyOn(global, "fetch").mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            Segunda: {
              almoco: { horario: "11:30 às 13:30", texto: "Carne de Sol (10 Kg)\nArroz" },
            },
          }),
          { status: 200 }
        )
      );
      const r3 = render(<TvRefeitorioPage />);
      await waitFor(() => {
        expect(screen.getAllByText(/Carne de Sol/i).length).toBeGreaterThan(0);
      });
      r3.unmount();

      // TvMuralPage com snapshot datado e JSON inválido (#588)
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_data_2026-12-14",
        JSON.stringify({
          almoco: {
            horario: "11:45 às 13:15",
            quantidadePessoas: "400",
            observacoes: "Servir quente",
            texto: "Moqueca (12 Kg)",
          },
        })
      );
      vi.spyOn(global, "fetch").mockRejectedValueOnce(new Error("Offline"));
      const r4 = render(<TvMuralPage />);
      await waitFor(() => {
        expect(screen.getAllByText(/Moqueca/i).length).toBeGreaterThan(0);
      });
      r4.unmount();

      localStorage.setItem("@gestao_refeitorio:cardapio_data_2026-12-14", "{bad");
      localStorage.setItem("@gestao_refeitorio:cardapio_semanal", "{bad");
      vi.spyOn(global, "fetch").mockRejectedValueOnce(new Error("Offline"));
      const r5 = render(<TvMuralPage />);
      await waitFor(() => {
        expect(screen.getAllByText(/Almoço/i).length).toBeGreaterThan(0);
      });
      r5.unmount();

      document.documentElement.requestFullscreen = origRequest;
      document.exitFullscreen = origExit;
    } finally {
      vi.useRealTimers();
    }
  });

  it("cobre horários, localStorage datado/semanal, erro JSON e clipboard no CardapioTvPage (#588)", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      const origClipboard = navigator.clipboard;
      Object.defineProperty(navigator, "clipboard", {
        configurable: true,
        value: { writeText: vi.fn().mockRejectedValueOnce(new Error("Sem permissão")) },
      });

      // Manhã (cafe) com cardápio datado
      vi.setSystemTime(new Date(2026, 11, 14, 8, 0, 0));
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_data_2026-12-14",
        JSON.stringify({
          cafe: { horario: "07:15 às 08:15", texto: "Cuscuz (5 Kg)\nCafé" },
        })
      );
      const r1 = render(<CardapioTvPage />);
      await waitFor(() => expect(screen.getAllByText(/07:15/i).length).toBeGreaterThan(0));
      // Troca para aba refeitorio (cobre limparQuantidadesParaRefeitorio) e clica copiar (erro clipboard)
      const tabRef = screen.queryByRole("button", { name: /Refeitório/i });
      if (tabRef) fireEvent.click(tabRef);
      const btnCopiar = screen.queryByRole("button", { name: /Copiar/i });
      if (btnCopiar) fireEvent.click(btnCopiar);
      r1.unmount();

      // Tarde (almoco) com cardápio semanal (sem datado)
      localStorage.clear();
      vi.setSystemTime(new Date(2026, 11, 14, 12, 0, 0));
      localStorage.setItem(
        "@gestao_refeitorio:cardapio_semanal",
        JSON.stringify({
          Segunda: { almoco: { pratoPrincipal: "Frango Assado", acompanhamentos: "Arroz" } },
        })
      );
      const r2 = render(<CardapioTvPage />);
      await waitFor(() => expect(screen.getAllByText(/Frango Assado/i).length).toBeGreaterThan(0));
      r2.unmount();

      // Noite (jantar) com JSON inválido
      localStorage.setItem("@gestao_refeitorio:cardapio_data_2026-12-14", "{invalido");
      vi.setSystemTime(new Date(2026, 11, 14, 19, 0, 0));
      const r3 = render(<CardapioTvPage />);
      await waitFor(() => expect(screen.getAllByText(/Jantar/i).length).toBeGreaterThan(0));
      r3.unmount();

      Object.defineProperty(navigator, "clipboard", { configurable: true, value: origClipboard });
    } finally {
      vi.useRealTimers();
    }
  });
});
