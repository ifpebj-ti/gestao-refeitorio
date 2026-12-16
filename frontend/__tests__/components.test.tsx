import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import Sidebar from "@/app/components/Sidebar";
import SeletorRefeicao, { obterRefeicaoPorHorario } from "@/app/components/SeletorRefeicao";
import CardapioCard from "@/app/components/CardapioCard";
import AppShell from "@/app/components/AppShell";

const mockLogout = vi.fn();
const mockSetMenuMobileAberto = vi.fn();
const mockDispensarBanner = vi.fn();
let mockAuthValues = {
  autenticado: true,
  carregando: false,
  perfil: "NUTRICIONISTA" as "ADMIN" | "COZINHA" | "NUTRICIONISTA",
  logout: mockLogout,
  menuMobileAberto: false,
  setMenuMobileAberto: mockSetMenuMobileAberto,
  totalAlertasPendentes: 0,
  bannerAlertasVisivel: false,
  dispensarBannerAlertas: mockDispensarBanner,
  versaoApp: null as string | null,
};

let mockPathname = "/consumo";
const mockReplace = vi.fn();

vi.mock("next/navigation", () => ({
  usePathname: () => mockPathname,
  useRouter: () => ({
    push: vi.fn(),
    replace: mockReplace,
  }),
}));

vi.mock("@/app/context/AuthContext", () => ({
  AuthProvider: ({ children }: { children: React.ReactNode }) => <div>{children}</div>,
  useAuth: () => mockAuthValues,
}));

vi.mock("@react-oauth/google", () => ({
  GoogleOAuthProvider: ({ children }: { children: React.ReactNode }) => <div>{children}</div>,
}));

describe("Componente Sidebar e controle de acesso por perfil (RBAC)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockAuthValues = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      logout: mockLogout,
      menuMobileAberto: false,
      setMenuMobileAberto: mockSetMenuMobileAberto,
      totalAlertasPendentes: 0,
      bannerAlertasVisivel: false,
      dispensarBannerAlertas: mockDispensarBanner,
      versaoApp: null,
    };
  });

  it("renderiza exclusivamente Gestão de Usuários para o perfil ADMIN", () => {
    mockAuthValues.perfil = "ADMIN";
    render(<Sidebar />);

    expect(screen.getByText("Gestão de Usuários")).toBeInTheDocument();
    expect(screen.queryByText("Consumo Diário")).not.toBeInTheDocument();
    expect(screen.queryByText("Entradas & Estoque")).not.toBeInTheDocument();
    expect(screen.getByText("Administrador")).toBeInTheDocument();
  });

  it("renderiza apenas links operacionais para o perfil COZINHA e exibe badge de alertas", () => {
    mockAuthValues.perfil = "COZINHA";
    mockAuthValues.totalAlertasPendentes = 4;
    mockAuthValues.menuMobileAberto = true;
    render(<Sidebar />);

    expect(screen.getByText("Consumo Diário")).toBeInTheDocument();
    expect(screen.getByText("Central de Alertas")).toBeInTheDocument();
    expect(screen.getByText("4")).toBeInTheDocument();
    expect(screen.queryByText("Entradas & Estoque")).not.toBeInTheDocument();
    expect(screen.queryByText("Gestão de Usuários")).not.toBeInTheDocument();

    fireEvent.click(screen.getByTitle("Fechar menu"));
    expect(mockSetMenuMobileAberto).toHaveBeenCalledWith(false);
  });

  it("renderiza todos os módulos para o perfil NUTRICIONISTA e aciona logout", () => {
    mockAuthValues.perfil = "NUTRICIONISTA";
    render(<Sidebar />);

    expect(screen.getByText("Consumo Diário")).toBeInTheDocument();
    expect(screen.getByText("Entradas & Estoque")).toBeInTheDocument();
    expect(screen.getByText("Notas Fiscais")).toBeInTheDocument();
    expect(screen.getByText("Cardápio Semanal")).toBeInTheDocument();
    expect(screen.getByText("Transmissão TV")).toBeInTheDocument();
    expect(screen.getByText("Relatórios & Indicadores")).toBeInTheDocument();
    expect(screen.getByText("Central de Alertas")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Encerrar Sessão"));
    expect(mockLogout).toHaveBeenCalledTimes(1);
  });

  it("exibe a versão da aplicação no rodapé quando disponível e oculta quando indisponível (#373)", () => {
    mockAuthValues.versaoApp = "0.19.0";
    const { rerender } = render(<Sidebar />);
    expect(screen.getByText("Versão 0.19.0")).toBeInTheDocument();

    mockAuthValues.versaoApp = null;
    rerender(<Sidebar />);
    expect(screen.queryByText(/Versão/i)).not.toBeInTheDocument();
    expect(screen.getByText("Encerrar Sessão")).toBeInTheDocument();
  });
});

describe("Componente SeletorRefeicao", () => {
  it("alterna entre Café da Manhã, Almoço e Jantar ao clicar", () => {
    const onChange = vi.fn();
    render(<SeletorRefeicao valor="Almoço" onChange={onChange} />);

    fireEvent.click(screen.getByText("Café"));
    expect(onChange).toHaveBeenCalledWith("Café da Manhã");

    fireEvent.click(screen.getByText("Jantar"));
    expect(onChange).toHaveBeenCalledWith("Jantar");
  });

  it("calcula a refeição sugerida conforme o horário do sistema", () => {
    vi.useFakeTimers();

    vi.setSystemTime(new Date("2026-11-14T08:00:00"));
    expect(obterRefeicaoPorHorario()).toBe("Café da Manhã");

    vi.setSystemTime(new Date("2026-11-14T12:30:00"));
    expect(obterRefeicaoPorHorario()).toBe("Almoço");

    vi.setSystemTime(new Date("2026-11-14T19:00:00"));
    expect(obterRefeicaoPorHorario()).toBe("Jantar");

    vi.useRealTimers();
  });
});

describe("Componente CardapioCard", () => {
  it("exibe mensagem padrão quando não há cardápio cadastrado", () => {
    render(
      <CardapioCard
        refeicao="Almoço"
        descricao="Nenhum cardápio cadastrado"
        modoFixo
      />
    );
    expect(
      screen.getByText("Nenhum cardápio cadastrado para esta refeição.")
    ).toBeInTheDocument();
  });

  it("renderiza itens estruturados, salada e observações no modo fixo", () => {
    render(
      <CardapioCard
        refeicao="Almoço"
        descricao=""
        modoFixo
        dadosRefeicao={{
          itens: [{ id: "1", nome: "Frango Grelhado", quantidade: "15kg" }],
          itensSalada: [{ id: "2", nome: "Alface e Tomate", quantidade: "5kg" }],
          observacoes: "Sem lactose na opção vegetariana",
        }}
      />
    );

    expect(screen.getByText("Frango Grelhado")).toBeInTheDocument();
    expect(screen.getByText("15kg")).toBeInTheDocument();
    expect(screen.getByText("Salada: Alface e Tomate")).toBeInTheDocument();
    expect(
      screen.getByText("Sem lactose na opção vegetariana")
    ).toBeInTheDocument();
  });

  it("normaliza cardápio a partir de texto livre e dados legados no modo padrão", () => {
    const { rerender } = render(
      <CardapioCard
        refeicao="Jantar"
        descricao=""
        responsavel="Dra. Camila"
        dadosRefeicao={{
          texto: "- Cuscuz (10kg)\n- Ovos mexidos (5kg)",
        }}
      />
    );

    expect(screen.getByText("Dra. Camila")).toBeInTheDocument();
    expect(screen.getByText("Cuscuz")).toBeInTheDocument();
    expect(screen.getByText("(10kg)")).toBeInTheDocument();

    rerender(
      <CardapioCard
        refeicao="Café da Manhã"
        descricao=""
        dadosRefeicao={{
          pratoPrincipal: "Pão com queijo",
          bebida: "Café com leite",
        }}
      />
    );

    expect(screen.getByText("Pão com queijo")).toBeInTheDocument();
    expect(screen.getByText("Bebida: Café com leite")).toBeInTheDocument();

    rerender(
      <CardapioCard
        refeicao="Almoço"
        descricao=""
        dadosRefeicao={{
          itens: [{ id: "1", nome: "Feijão Preto", quantidade: "10kg" }],
          itensSalada: [{ id: "2", nome: "Alface", quantidade: "2kg" }],
          acompanhamentos: "Arroz Branco",
          saladaSobremesa: "Melancia",
          observacoes: "Sem pimenta",
        }}
      />
    );
    expect(screen.getByText("Feijão Preto")).toBeInTheDocument();
    expect(screen.getByText(/Alface/i)).toBeInTheDocument();

    rerender(<CardapioCard refeicao="Jantar" descricao="" />);
    expect(screen.getByText(/Jantar/i)).toBeInTheDocument();

    rerender(
      <CardapioCard
        refeicao="Almoço"
        descricao="Arroz e Feijão"
        modoFixo
        dadosRefeicao={{
          itens: [{ id: "1", nome: "Arroz", quantidade: "5kg" }],
          itensSalada: [{ id: "2", nome: "Alface" }],
          observacoes: "Sem pimenta",
        }}
      />
    );
    expect(screen.getByText(/Sem pimenta/i)).toBeInTheDocument();

    rerender(
      <CardapioCard
        refeicao="Jantar"
        descricao="Sopa de Legumes"
        modoFixo
        dadosRefeicao={{ texto: "Sopa de Legumes" }}
      />
    );
    expect(screen.getByText(/Sopa de Legumes/i)).toBeInTheDocument();

    rerender(
      <CardapioCard
        refeicao="Almoço"
        descricao=""
        modoFixo
        dadosRefeicao={{
          pratoPrincipal: "Bife",
          acompanhamentos: "Arroz",
          saladaSobremesa: "Salada",
          bebida: "Suco",
          observacoes: "Sem sal",
        }}
      />
    );
    expect(screen.getByText(/Sem sal/i)).toBeInTheDocument();

    rerender(<CardapioCard refeicao="Café" descricao="Cuscuz" modoFixo />);
    expect(screen.getByText(/Cuscuz/i)).toBeInTheDocument();
  });

  it("renderiza AppShell em estados de carregamento, não autenticado e com banner de alertas", () => {
    mockAuthValues.carregando = true;
    const { rerender, container } = render(
      <AppShell clientId="client-id-teste">
        <span>Conteúdo</span>
      </AppShell>
    );
    expect(container.querySelector(".animate-spin")).toBeInTheDocument();

    mockAuthValues.carregando = false;
    mockAuthValues.autenticado = false;
    rerender(
      <AppShell clientId="client-id-teste">
        <span>Conteúdo Público</span>
      </AppShell>
    );
    expect(screen.getByText(/Verificando autorização/i)).toBeInTheDocument();

    mockAuthValues.autenticado = true;
    mockAuthValues.perfil = "COZINHA";
    mockAuthValues.bannerAlertasVisivel = true;
    mockAuthValues.totalAlertasPendentes = 3;
    rerender(
      <AppShell clientId="client-id-teste">
        <span>Conteúdo Interno</span>
      </AppShell>
    );
    expect(screen.getByText("Conteúdo Interno")).toBeInTheDocument();
  });

  it("cobre CardapioCard com responsável via localStorage, insumosPlanejados e modo recolhido (#569)", () => {
    localStorage.setItem("@gestao_refeitorio:cardapio_nutricionista", "Nutri Clara");
    const { rerender } = render(
      <CardapioCard
        refeicao="Almoço"
        descricao=""
        dadosRefeicao={{
          quantidadePessoas: "350",
          insumosPlanejados: [{ nome: "Feijão", quantidadeTotal: 15, unidadeMedida: "Kg" }],
        }}
      />
    );
    expect(screen.getByText(/Nutri Clara/i)).toBeInTheDocument();

    const btnToggle = screen.queryByRole("button");
    if (btnToggle) fireEvent.click(btnToggle);

    rerender(
      <CardapioCard
        refeicao="Jantar"
        descricao="Nenhum cardápio cadastrado para esta refeição."
        responsavel="Nutri Pedro"
      />
    );
    expect(screen.getByText(/Nutri Pedro/i)).toBeInTheDocument();
  });

  it("cobre texto livre, itens/itensSalada mistos e descrição com bullet no CardapioCard (#588)", () => {
    const { rerender } = render(
      <CardapioCard
        refeicao="Almoço"
        descricao=""
        dadosRefeicao={{
          texto: "- Arroz Branco (10 Kg)\n• Feijão Preto\n- \n",
        }}
      />
    );
    expect(screen.getByText(/Arroz Branco/i)).toBeInTheDocument();
    expect(screen.getByText(/Feijão Preto/i)).toBeInTheDocument();

    rerender(
      <CardapioCard
        refeicao="Almoço"
        descricao=""
        dadosRefeicao={{
          itens: [
            { id: "i1", nome: "Frango", quantidade: "20 Kg" },
            { id: "i2", nome: "Farofa", quantidade: "" },
            { id: "i3", nome: "   ", quantidade: "1 Kg" },
          ],
          itensSalada: [
            { id: "s1", nome: "Salada Tropical", quantidade: "5 Kg" },
            { id: "s2", nome: "Alface", quantidade: "" },
            { id: "s3", nome: "  ", quantidade: "" },
          ],
        }}
      />
    );
    expect(screen.getByText(/Salada Tropical/i)).toBeInTheDocument();
    expect(screen.getByText(/Salada: Alface/i)).toBeInTheDocument();

    rerender(
      <CardapioCard
        refeicao="Jantar"
        descricao="Sopa de Legumes (15 L) • Pão Francês"
      />
    );
    expect(screen.getByText(/Sopa de Legumes/i)).toBeInTheDocument();
    expect(screen.getByText(/Pão Francês/i)).toBeInTheDocument();
  });

  it("cobre redirecionamentos RBAC, rotas públicas TV e login no AppShell (#588)", () => {
    mockAuthValues.carregando = false;
    mockAuthValues.autenticado = true;
    mockReplace.mockClear();

    // TV pública
    mockPathname = "/tv";
    const { rerender, unmount } = render(
      <AppShell clientId="cid"><span>TV</span></AppShell>
    );
    expect(screen.getByText("TV")).toBeInTheDocument();

    // Auth page logado como ADMIN -> /usuarios
    mockPathname = "/login";
    mockAuthValues.perfil = "ADMIN";
    rerender(<AppShell clientId="cid"><span>Login</span></AppShell>);
    expect(mockReplace).toHaveBeenCalledWith("/usuarios");

    // Auth page logado como COZINHA -> /consumo
    mockAuthValues.perfil = "COZINHA";
    rerender(<AppShell clientId="cid"><span>Login</span></AppShell>);
    expect(mockReplace).toHaveBeenCalledWith("/consumo");

    // COZINHA em rota restrita /estoque -> /consumo
    mockPathname = "/estoque";
    rerender(<AppShell clientId="cid"><span>Restrito</span></AppShell>);
    expect(mockReplace).toHaveBeenCalledWith("/consumo");

    // NUTRICIONISTA em /usuarios -> /consumo
    mockAuthValues.perfil = "NUTRICIONISTA";
    mockPathname = "/usuarios";
    rerender(<AppShell clientId="cid"><span>Users</span></AppShell>);
    expect(mockReplace).toHaveBeenCalledWith("/consumo");

    // ADMIN em rota não-/usuarios -> /usuarios
    mockAuthValues.perfil = "ADMIN";
    mockPathname = "/estoque";
    rerender(<AppShell clientId="cid"><span>AdminOut</span></AppShell>);
    expect(mockReplace).toHaveBeenCalledWith("/usuarios");

    // Restaura pathname
    mockPathname = "/consumo";
    unmount();
  });
});

