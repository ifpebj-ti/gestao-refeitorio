import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { AuthProvider, useAuth } from "@/app/context/AuthContext";
import LoginPage from "@/app/page";
import {
  limparSessaoLocal,
  salvarSessaoToken,
  STORAGE_USER_KEY,
  STORAGE_PERFIL_KEY,
} from "@/lib/authSession";

const mockPush = vi.fn();
const mockReplace = vi.fn();

vi.mock("next/navigation", () => ({
  useRouter: () => ({
    push: mockPush,
    replace: mockReplace,
  }),
  usePathname: () => "/",
}));

vi.mock("@react-oauth/google", () => ({
  GoogleLogin: ({
    onSuccess,
    onError,
  }: {
    onSuccess: (res: { credential?: string }) => void;
    onError: () => void;
  }) => (
    <div>
      <button
        type="button"
        onClick={() => onSuccess({ credential: "google-id-token-valido" })}
      >
        Simular Google Sucesso
      </button>
      <button type="button" onClick={() => onError()}>
        Simular Google Erro
      </button>
      <button type="button" onClick={() => onSuccess({})}>
        Simular Google Vazio
      </button>
    </div>
  ),
}));

function criarJwtValido(expOffsetSegundos = 3600): string {
  const header = btoa(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = btoa(
    JSON.stringify({
      sub: "user@ifpe.edu.br",
      exp: Math.floor(Date.now() / 1000) + expOffsetSegundos,
    })
  );
  return `${header}.${payload}.assinatura`;
}

function ConsumidorAuthTeste() {
  const {
    autenticado,
    perfil,
    usuario,
    logout,
    toggleMenuMobile,
    fecharMenuMobile,
    dispensarBannerAlertas,
  } = useAuth();
  return (
    <div>
      <span data-testid="auth-status">{autenticado ? "LOGADO" : "DESLOGADO"}</span>
      <span data-testid="auth-perfil">{perfil}</span>
      <span data-testid="auth-email">{usuario?.email || "NENHUM"}</span>
      <button type="button" onClick={logout}>
        Sair
      </button>
      <button type="button" onClick={toggleMenuMobile}>
        ToggleMobile
      </button>
      <button type="button" onClick={fecharMenuMobile}>
        FecharMobile
      </button>
      <button type="button" onClick={dispensarBannerAlertas}>
        DispensarBanner
      </button>
    </div>
  );
}

describe("Tela de Login e Contexto de Autenticação (AuthContext + LoginPage)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.clearAllMocks();
    localStorage.clear();
    sessionStorage.clear();
    limparSessaoLocal();
  });

  it("alterna entre login Google e usuário/senha, limpando a senha ao voltar", async () => {
    render(
      <AuthProvider>
        <LoginPage />
      </AuthProvider>
    );

    expect(screen.getByText("Entre com sua conta Google")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Entrar com usuário e senha"));
    expect(screen.getByText("Informe seu usuário e senha")).toBeInTheDocument();

    const formLogin = screen.getByRole("button", { name: "Entrar" }).closest("form");
    expect(formLogin).toHaveAttribute("method", "post");

    const inputUsuario = screen.getByLabelText("Usuário") as HTMLInputElement;
    const inputSenha = screen.getByLabelText("Senha") as HTMLInputElement;

    fireEvent.change(inputUsuario, { target: { value: "cozinha@ifpe.edu.br" } });
    fireEvent.change(inputSenha, { target: { value: "MinhaSenhaSuperForte123" } });
    expect(inputSenha.value).toBe("MinhaSenhaSuperForte123");

    // Voltar para Google e reabrir formulário: senha não deve permanecer preenchida
    fireEvent.click(screen.getByText("Voltar"));
    expect(screen.getByText("Entre com sua conta Google")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Entrar com usuário e senha"));
    const inputSenhaAposVoltar = screen.getByLabelText("Senha") as HTMLInputElement;
    expect(inputSenhaAposVoltar.value).toBe("");
    expect(localStorage.getItem("senha")).toBeNull();
  });

  it("autentica com usuário e senha via POST /api/auth/local e redireciona conforme o perfil", async () => {
    const token = criarJwtValido(3600);
    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(
        JSON.stringify({
          token,
          nome: "Sami Cozinheira",
          email: "cozinha@ifpe.edu.br",
          perfil: "COZINHA",
        }),
        { status: 200 }
      )
    );

    render(
      <AuthProvider>
        <LoginPage />
      </AuthProvider>
    );

    fireEvent.click(screen.getByText("Entrar com usuário e senha"));
    fireEvent.change(screen.getByLabelText("Usuário"), {
      target: { value: "cozinha@ifpe.edu.br" },
    });
    fireEvent.change(screen.getByLabelText("Senha"), {
      target: { value: "SenhaValidaCom12Chars" },
    });

    fireEvent.submit(screen.getByRole("button", { name: "Entrar" }).closest("form")!);

    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/consumo");
    });
  });

  it("exibe mensagens específicas para erros 401 e 429 no login com usuário e senha", async () => {
    const fetchMock = vi.spyOn(global, "fetch");

    render(
      <AuthProvider>
        <LoginPage />
      </AuthProvider>
    );

    fireEvent.click(screen.getByText("Entrar com usuário e senha"));

    // 1. Testar erro 401
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 401 }));
    fireEvent.change(screen.getByLabelText("Usuário"), {
      target: { value: "admin@ifpe.edu.br" },
    });
    fireEvent.change(screen.getByLabelText("Senha"), {
      target: { value: "SenhaIncorreta123" },
    });
    fireEvent.submit(screen.getByRole("button", { name: "Entrar" }).closest("form")!);

    await waitFor(() => {
      expect(screen.getByRole("alert")).toHaveTextContent(
        "E-mail ou senha inválidos."
      );
    });

    // 2. Testar erro 429 (Rate limit)
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 429 }));
    fireEvent.change(screen.getByLabelText("Senha"), {
      target: { value: "OutraTentativa123" },
    });
    fireEvent.submit(screen.getByRole("button", { name: "Entrar" }).closest("form")!);

    await waitFor(() => {
      expect(screen.getByRole("alert")).toHaveTextContent(
        "Muitas tentativas. Tente novamente em alguns minutos."
      );
    });
  });

  it("autentica com Google para perfil ADMIN redirecionando para /usuarios e trata erro no login Google", async () => {
    const token = criarJwtValido(3600);
    const fetchMock = vi.spyOn(global, "fetch");

    render(
      <AuthProvider>
        <LoginPage />
      </AuthProvider>
    );

    // Erro de popup do Google
    fireEvent.click(screen.getByText("Simular Google Erro"));
    expect(screen.getByRole("alert")).toHaveTextContent(
      "Falha ao abrir a autenticação do Google. Tente novamente."
    );

    // Sucesso Google como ADMIN
    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          token,
          nome: "Raphaela Admin",
          email: "admin@ifpe.edu.br",
          perfil: "ADMIN",
        }),
        { status: 200 }
      )
    );

    fireEvent.click(screen.getByText("Simular Google Sucesso"));

    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/usuarios");
    });
  });

  it("restaura sessão existente e realiza logout limpando credenciais", async () => {
    const token = criarJwtValido(3600);
    salvarSessaoToken(token);
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({
        nome: "Nutri IFPE",
        email: "nutri@ifpe.edu.br",
        perfil: "NUTRICIONISTA",
      })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "NUTRICIONISTA");

    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify([]), { status: 200 })
    );

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("LOGADO");
      expect(screen.getByTestId("auth-perfil")).toHaveTextContent("NUTRICIONISTA");
      expect(screen.getByTestId("auth-email")).toHaveTextContent("nutri@ifpe.edu.br");
    });

    fireEvent.click(screen.getByText("ToggleMobile"));
    fireEvent.click(screen.getByText("FecharMobile"));
    fireEvent.click(screen.getByText("DispensarBanner"));
    fireEvent.click(screen.getByText("Sair"));

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("DESLOGADO");
    });
  });

  it("restaura sessão via GET /api/auth/me ao reabrir aba sem JWT em memória (cookie HttpOnly — #489)", async () => {
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({
        nome: "Nutri IFPE",
        email: "nutri@ifpe.edu.br",
        perfil: "NUTRICIONISTA",
      })
    );

    const fetchMock = vi.spyOn(global, "fetch").mockImplementation((input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url.includes("/auth/me")) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              nome: "Nutri IFPE",
              email: "nutri@ifpe.edu.br",
              perfil: "NUTRICIONISTA",
            }),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("LOGADO");
      expect(screen.getByTestId("auth-perfil")).toHaveTextContent("NUTRICIONISTA");
      expect(screen.getByTestId("auth-email")).toHaveTextContent("nutri@ifpe.edu.br");
    });
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringContaining("/auth/me"),
      expect.objectContaining({ credentials: "include" })
    );
  });

  it("limpa sessão local se GET /api/auth/me retornar 401 ao reabrir aba (#489)", async () => {
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({
        nome: "Nutri IFPE",
        email: "nutri@ifpe.edu.br",
        perfil: "NUTRICIONISTA",
      })
    );

    vi.spyOn(global, "fetch").mockResolvedValueOnce(new Response(null, { status: 401 }));

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("DESLOGADO");
    });
    expect(localStorage.getItem(STORAGE_USER_KEY)).toBeNull();
  });

  it("encerra sessão local ao receber EVENTO_SESSAO_EXPIRADA", async () => {
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({
        nome: "Nutri IFPE",
        email: "nutri@ifpe.edu.br",
        perfil: "NUTRICIONISTA",
      })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "NUTRICIONISTA");

    vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(
        JSON.stringify({
          nome: "Nutri IFPE",
          email: "nutri@ifpe.edu.br",
          perfil: "NUTRICIONISTA",
        }),
        { status: 200 }
      )
    );

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("LOGADO");
    });

    window.dispatchEvent(new Event("gestao_refeitorio:sessao_expirada"));

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("DESLOGADO");
    });
  });

  it("executa loginComGoogle e loginComCredenciais com sucesso (ADMIN/COZINHA) e trata erros 401/403/429", async () => {
    function ConsumidorLoginTeste() {
      const { loginComGoogle, loginComCredenciais, autenticado, perfil } = useAuth();
      const [erroLogin, setErroLogin] = React.useState("");
      return (
        <div>
          <span data-testid="login-status">{autenticado ? perfil : "DESLOGADO"}</span>
          <span data-testid="login-erro">{erroLogin}</span>
          <button
            type="button"
            onClick={() =>
              loginComGoogle("id-token").catch((e: Error) => setErroLogin(e.message))
            }
          >
            LoginGoogle
          </button>
          <button
            type="button"
            onClick={() =>
              loginComCredenciais("user@ifpe.edu.br", "123456").catch((e: Error) =>
                setErroLogin(e.message)
              )
            }
          >
            LoginLocal
          </button>
        </div>
      );
    }

    let googleCalls = 0;
    let localCalls = 0;
    vi.spyOn(global, "fetch").mockImplementation((input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url.includes("/auth/google")) {
        googleCalls += 1;
        if (googleCalls === 1) {
          return Promise.resolve(new Response(null, { status: 403 }));
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              token: criarJwtValido(),
              nome: "Admin",
              email: "admin@ifpe.edu.br",
              perfil: "ADMIN",
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes("/auth/local")) {
        localCalls += 1;
        if (localCalls === 1) {
          return Promise.resolve(new Response(null, { status: 401 }));
        }
        if (localCalls === 2) {
          return Promise.resolve(new Response(null, { status: 429 }));
        }
        if (localCalls === 3) {
          return Promise.resolve(
            new Response(JSON.stringify({ mensagem: "Erro interno" }), { status: 500 })
          );
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              token: criarJwtValido(),
              nome: "Cozinha",
              email: "cozinha@ifpe.edu.br",
              perfil: "COZINHA",
            }),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });

    render(
      <AuthProvider>
        <ConsumidorLoginTeste />
      </AuthProvider>
    );

    fireEvent.click(screen.getByText("LoginGoogle"));
    await waitFor(() => {
      expect(screen.getByTestId("login-erro")).toHaveTextContent(
        "E-mail não autorizado ou inativo no sistema."
      );
    });

    fireEvent.click(screen.getByText("LoginGoogle"));
    await waitFor(() => {
      expect(screen.getByTestId("login-status")).toHaveTextContent("ADMIN");
      expect(mockPush).toHaveBeenCalledWith("/usuarios");
    });

    fireEvent.click(screen.getByText("LoginLocal"));
    await waitFor(() => {
      expect(screen.getByTestId("login-erro")).toHaveTextContent("E-mail ou senha inválidos.");
    });

    fireEvent.click(screen.getByText("LoginLocal"));
    await waitFor(() => {
      expect(screen.getByTestId("login-erro")).toHaveTextContent(
        "Muitas tentativas. Tente novamente em alguns minutos."
      );
    });

    fireEvent.click(screen.getByText("LoginLocal"));
    await waitFor(() => {
      expect(screen.getByTestId("login-erro")).toHaveTextContent("Erro interno");
    });

    fireEvent.click(screen.getByText("LoginLocal"));
    await waitFor(() => {
      expect(screen.getByTestId("login-status")).toHaveTextContent("COZINHA");
      expect(mockPush).toHaveBeenCalledWith("/consumo");
    });
  });

  it("limpa localStorage corrompido no AuthProvider e carrega alertas para NUTRICIONISTA", async () => {
    localStorage.setItem(STORAGE_USER_KEY, "{json-invalido");
    vi.spyOn(global, "fetch").mockResolvedValue(new Response(JSON.stringify([]), { status: 200 }));

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("DESLOGADO");
    });
    expect(localStorage.getItem(STORAGE_USER_KEY)).toBeNull();
  });

  it("carrega alertas globais e versão do sistema para NUTRICIONISTA autenticado", async () => {
    salvarSessaoToken(criarJwtValido(3600));
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Nutri", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "NUTRICIONISTA");

    vi.spyOn(global, "fetch").mockImplementation((input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url.includes("/produtos")) {
        return Promise.resolve(
          new Response(
            JSON.stringify([
              { id: "p1", nome: "Arroz", categoria: "Grãos", unidadeMedida: "Kg", quantidadeMinima: 20, saldoTotal: 5 },
            ]),
            { status: 200 }
          )
        );
      }
      if (url.includes("/movimentacoes")) {
        return Promise.resolve(
          new Response(
            JSON.stringify({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 1 }),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(new Response(JSON.stringify({ version: "0.21.0" }), { status: 200 }));
    });

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("LOGADO");
    });

    // Logout quando fetch falha (catch silencioso)
    vi.spyOn(global, "fetch").mockRejectedValueOnce(new Error("Offline"));
    fireEvent.click(screen.getByText("Sair"));
    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("DESLOGADO");
    });
  });

  it("propaga erro de rede em loginComGoogle e loginComCredenciais", async () => {
    function ConsumidorErroRede() {
      const { loginComGoogle, loginComCredenciais } = useAuth();
      const [msg, setMsg] = React.useState("");
      return (
        <div>
          <span data-testid="rede-erro">{msg}</span>
          <button
            type="button"
            onClick={() => loginComGoogle("tok").catch((e: Error) => setMsg(e.message))}
          >
            ErroGoogle
          </button>
          <button
            type="button"
            onClick={() => loginComCredenciais("a@b.com", "123").catch((e: Error) => setMsg(e.message))}
          >
            ErroLocal
          </button>
        </div>
      );
    }

    vi.spyOn(global, "fetch").mockRejectedValue(new Error("Falha de rede"));
    render(
      <AuthProvider>
        <ConsumidorErroRede />
      </AuthProvider>
    );

    fireEvent.click(screen.getByText("ErroGoogle"));
    await waitFor(() => {
      expect(screen.getByTestId("rede-erro")).toHaveTextContent("Falha de rede");
    });

    fireEvent.click(screen.getByText("ErroLocal"));
    await waitFor(() => {
      expect(screen.getByTestId("rede-erro")).toHaveTextContent("Falha de rede");
    });
  });

  it("carrega alertas com lote vencendo e trata erro ao buscar alertas globais", async () => {
    const hoje = new Date();
    const emDoisDias = new Date(hoje.getTime() + 2 * 24 * 60 * 60 * 1000);
    const dataVal = `${emDoisDias.getFullYear()}-${String(emDoisDias.getMonth() + 1).padStart(2, "0")}-${String(emDoisDias.getDate()).padStart(2, "0")}`;

    salvarSessaoToken(criarJwtValido(3600));
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Nutri", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "NUTRICIONISTA");

    vi.spyOn(global, "fetch").mockImplementation((input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url.includes("/produtos")) {
        return Promise.resolve(
          new Response(
            JSON.stringify([
              { id: "p1", nome: "Leite", categoria: "Laticínios", unidadeMedida: "Lt", controlaValidade: true, saldoTotal: 10 },
            ]),
            { status: 200 }
          )
        );
      }
      if (url.includes("/movimentacoes")) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              content: [
                { id: "m1", produtoId: "p1", localId: "l1", tipo: "ENTRADA", quantidade: 10, data: "2026-12-01", origem: "EXTERNA", valor: 50, dataValidade: dataVal },
              ],
              page: 0,
              size: 20,
              totalElements: 1,
              totalPages: 1,
            }),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(new Response(null, { status: 500 }));
    });

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("LOGADO");
    });
  });

  it("cobre AuthProvider com perfil COZINHA, erro em alertas globais e obterVersaoApp nulo (#569)", async () => {
    salvarSessaoToken(criarJwtValido(3600));
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Cozinha", email: "coz@ifpe.edu.br", perfil: "COZINHA" })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "COZINHA");

    vi.spyOn(global, "fetch").mockRejectedValue(new Error("Falha de rede global"));

    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("LOGADO");
    });
  });

  it("limpa token expirado na inicialização e restaura sessão via /api/auth/me com cookie (#569)", async () => {
    // 1. Token expirado no localStorage
    salvarSessaoToken(criarJwtValido(-60));
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Expirado", email: "exp@ifpe.edu.br", perfil: "NUTRICIONISTA" })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "NUTRICIONISTA");

    const { unmount } = render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );
    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("DESLOGADO");
    });
    unmount();

    // 2. Sem token, mas com userSalvo -> restaura via /api/auth/me (200)
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Cookie User", email: "cookie@ifpe.edu.br", perfil: "ADMIN" })
    );
    vi.spyOn(global, "fetch").mockImplementation((input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url.includes("/auth/me")) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              nome: "Cookie User",
              email: "cookie@ifpe.edu.br",
              perfil: "ADMIN",
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes("/versao")) {
        return Promise.resolve(new Response(JSON.stringify({ versao: "1.2.3" }), { status: 200 }));
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });

    const authMeOk = render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );
    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("LOGADO");
    });
    authMeOk.unmount();

    // 3. /api/auth/me retorna 401 -> limpa sessão
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Inválido", email: "inv@ifpe.edu.br", perfil: "COZINHA" })
    );
    vi.spyOn(global, "fetch").mockResolvedValueOnce(new Response(null, { status: 401 }));
    render(
      <AuthProvider>
        <ConsumidorAuthTeste />
      </AuthProvider>
    );
    await waitFor(() => {
      expect(screen.getByTestId("auth-status")).toHaveTextContent("DESLOGADO");
    });
  });

  it("exercita controles de menu mobile, banner de alertas e logout com falha de rede no AuthContext (#569)", async () => {
    function ControlesAuthTeste() {
      const { toggleMenuMobile, fecharMenuMobile, dispensarBannerAlertas, setMenuMobileAberto, logout, menuMobileAberto, bannerAlertasVisivel } = useAuth();
      return (
        <div>
          <span data-testid="menu-state">{String(menuMobileAberto)}</span>
          <span data-testid="banner-state">{String(bannerAlertasVisivel)}</span>
          <button type="button" onClick={toggleMenuMobile}>ToggleMenu</button>
          <button type="button" onClick={fecharMenuMobile}>FecharMenu</button>
          <button type="button" onClick={() => setMenuMobileAberto(true)}>AbrirMenu</button>
          <button type="button" onClick={dispensarBannerAlertas}>DispensarBanner</button>
          <button type="button" onClick={() => logout()}>Sair</button>
        </div>
      );
    }

    salvarSessaoToken(criarJwtValido(3600));
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Nutri", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "NUTRICIONISTA");

    vi.spyOn(global, "fetch").mockRejectedValue(new Error("Sem rede"));

    render(
      <AuthProvider>
        <ControlesAuthTeste />
      </AuthProvider>
    );

    fireEvent.click(screen.getByText("ToggleMenu"));
    expect(screen.getByTestId("menu-state")).toHaveTextContent("true");
    fireEvent.click(screen.getByText("FecharMenu"));
    expect(screen.getByTestId("menu-state")).toHaveTextContent("false");
    fireEvent.click(screen.getByText("AbrirMenu"));
    expect(screen.getByTestId("menu-state")).toHaveTextContent("true");
    fireEvent.click(screen.getByText("DispensarBanner"));
    expect(screen.getByTestId("banner-state")).toHaveTextContent("false");
    fireEvent.click(screen.getByText("Sair"));
  });

  it("cobre useAuth fora do provider, visibilitychange, focus e erros 500/não-JSON no AuthContext (#588)", async () => {
    const spyErr = vi.spyOn(console, "error").mockImplementation(() => {});
    function SemProvider() {
      useAuth();
      return null;
    }
    expect(() => render(<SemProvider />)).toThrow(
      "useAuth deve ser utilizado dentro de um AuthProvider"
    );
    spyErr.mockRestore();

    function AcoesLogin() {
      const { loginComGoogle, loginComCredenciais, logout } = useAuth();
      const [msg, setMsg] = React.useState("");
      return (
        <div>
          <span data-testid="acao-msg">{msg}</span>
          <button
            type="button"
            onClick={() =>
              loginComGoogle("tok").catch((e: Error) => setMsg(e.message))
            }
          >
            G
          </button>
          <button
            type="button"
            onClick={() =>
              loginComCredenciais("a@b.com", "123").catch((e: Error) => setMsg(e.message))
            }
          >
            L
          </button>
          <button type="button" onClick={() => logout()}>
            O
          </button>
        </div>
      );
    }

    salvarSessaoToken(criarJwtValido(3600));
    localStorage.setItem("@gestao_refeitorio:total_alertas", "7");
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "Admin", email: "a@ifpe.edu.br", perfil: "ADMIN" })
    );
    localStorage.setItem(STORAGE_PERFIL_KEY, "ADMIN");

    vi.spyOn(global, "fetch").mockImplementation((input) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url.includes("/auth/google")) {
        return Promise.resolve(new Response(JSON.stringify({ mensagem: "Google negado" }), { status: 403 }));
      }
      if (url.includes("/auth/local")) {
        return Promise.resolve(new Response("erro bruto", { status: 500 }));
      }
      if (url.includes("/versao")) {
        return Promise.resolve(new Response(JSON.stringify({ versao: "0.26.0" }), { status: 200 }));
      }
      if (url.includes("/produtos")) {
        return Promise.resolve(
          new Response(
            JSON.stringify([{ id: "p1", nome: "Arroz", categoria: "Grãos & Cereais", unidadeMedida: "Kg", saldoTotal: 0, quantidadeMinima: 10 }]),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });

    render(
      <AuthProvider>
        <AcoesLogin />
      </AuthProvider>
    );

    Object.defineProperty(document, "visibilityState", { configurable: true, value: "visible" });
    window.dispatchEvent(new Event("visibilitychange"));
    window.dispatchEvent(new Event("focus"));
    window.dispatchEvent(
      new StorageEvent("storage", { key: STORAGE_USER_KEY, newValue: null })
    );

    fireEvent.click(screen.getByText("G"));
    await waitFor(() => expect(screen.getByTestId("acao-msg")).toHaveTextContent("Google negado"));

    fireEvent.click(screen.getByText("L"));
    await waitFor(() =>
      expect(screen.getByTestId("acao-msg")).toHaveTextContent("E-mail ou senha inválidos.")
    );

    fireEvent.click(screen.getByText("O"));
  });

  it("cobre restauração sem perfil salvo, token expirado no foco e erro em /auth/me (#588)", async () => {
    const mockFetch = vi.spyOn(global, "fetch").mockResolvedValue(
      new Response(JSON.stringify({ message: "Unauthorized" }), { status: 401 })
    );
    localStorage.clear();
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "User", email: "u@ifpe.edu.br", perfil: "COZINHA" })
    );
    // Sem STORAGE_PERFIL_KEY + sem token -> dispara /auth/me -> 401 -> limpa sessão
    const r1 = render(
      <AuthProvider>
        <span>ok</span>
      </AuthProvider>
    );
    await waitFor(() => expect(mockFetch).toHaveBeenCalled());
    r1.unmount();

    // Token válido sem STORAGE_PERFIL_KEY + depois storage com valor não-nulo
    salvarSessaoToken(criarJwtValido(3600));
    localStorage.setItem(
      STORAGE_USER_KEY,
      JSON.stringify({ nome: "User2", email: "u2@ifpe.edu.br", perfil: "NUTRICIONISTA" })
    );
    localStorage.removeItem(STORAGE_PERFIL_KEY);
    const r2 = render(
      <AuthProvider>
        <span>ok2</span>
      </AuthProvider>
    );
    window.dispatchEvent(new StorageEvent("storage", { key: STORAGE_USER_KEY, newValue: "{}" }));
    Object.defineProperty(document, "visibilityState", { configurable: true, value: "hidden" });
    window.dispatchEvent(new Event("visibilitychange"));
    // Token expirado no evento de foco -> dispara verificarValidadeAtiva -> handleSessaoExpirada
    salvarSessaoToken(criarJwtValido(-60));
    window.dispatchEvent(new Event("focus"));
    r2.unmount();
  });

  it("cobre erro de credencial vazia e voltarParaGoogle em LoginPage (#588)", async () => {
    render(
      <AuthProvider>
        <LoginPage />
      </AuthProvider>
    );
    const btnCred = screen.getByRole("button", { name: /usuário e senha|Entrar com senha/i });
    fireEvent.click(btnCred);
    fireEvent.submit(screen.getByRole("button", { name: /^Entrar$/i }).closest("form")!);
    await waitFor(() =>
      expect(screen.getByText(/Informe seu usuário \(e-mail\) e senha/i)).toBeInTheDocument()
    );
    const btnVoltar = screen.queryAllByRole("button", { name: /Google/i })[0];
    if (btnVoltar) fireEvent.click(btnVoltar);
    fireEvent.click(screen.getByText("Simular Google Vazio"));
    await waitFor(() =>
      expect(screen.getByText(/Nenhuma credencial retornada pelo Google/i)).toBeInTheDocument()
    );
    const fGoogle = vi.spyOn(global, "fetch").mockRejectedValueOnce("erro_nao_error");
    fireEvent.click(screen.getByText("Simular Google Sucesso"));
    await waitFor(() =>
      expect(screen.getByText(/E-mail não autorizado ou inativo no sistema/i)).toBeInTheDocument()
    );
    fGoogle.mockRestore();
  });

  it("carrega contagem global de alertas via produtoService no AuthContext (#588)", async () => {
    const { produtoService } = await import("@/lib/produtos");
    const movMod = await import("@/lib/movimentacoes");
    const prodSpy = vi.spyOn(produtoService, "listar").mockResolvedValueOnce([
      { id: "p-alert", nome: "Leite", categoria: "Laticínios", unidadeMedida: "L", saldoTotal: 0, quantidadeMinima: 5 },
    ]);
    const movSpy = vi.spyOn(movMod, "listarHistoricoApi").mockRejectedValueOnce(new Error("Offline"));

    salvarSessaoToken(criarJwtValido(3600));
    localStorage.setItem(STORAGE_USER_KEY, JSON.stringify({ nome: "N", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" }));
    localStorage.setItem(STORAGE_PERFIL_KEY, "NUTRICIONISTA");

    const { unmount } = render(
      <AuthProvider>
        <span>alertas</span>
      </AuthProvider>
    );
    await waitFor(() => expect(prodSpy).toHaveBeenCalled());
    await waitFor(() => expect(movSpy).toHaveBeenCalled());
    unmount();
  });
});

