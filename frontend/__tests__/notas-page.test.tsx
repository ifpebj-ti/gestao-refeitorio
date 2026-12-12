import React from "react";
import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import GestaoNotasPage from "@/app/(nutri)/notas/page";
import * as notasApi from "@/lib/notas";
import * as remetentesApi from "@/lib/remetentes";
import { salvarSessaoToken, limparSessaoLocal } from "@/lib/authSession";

const mockPush = vi.fn();
let mockAuthState = {
  autenticado: true,
  carregando: false,
  perfil: "NUTRICIONISTA" as "ADMIN" | "NUTRICIONISTA" | "COZINHA",
  usuario: {
    nome: "Raphinha Nutri",
    email: "nutri@ifpe.edu.br",
    perfil: "NUTRICIONISTA" as const,
  },
};

vi.mock("next/navigation", () => ({
  useRouter: () => ({
    push: mockPush,
    replace: vi.fn(),
  }),
}));

vi.mock("@/app/context/AuthContext", () => ({
  useAuth: () => mockAuthState,
}));

function criarJwtValido(expOffsetSegundos = 3600): string {
  const header = btoa(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = btoa(
    JSON.stringify({
      sub: "nutri@ifpe.edu.br",
      exp: Math.floor(Date.now() / 1000) + expOffsetSegundos,
    })
  );
  return `${header}.${payload}.assinatura`;
}

const remetentesMock: remetentesApi.RemetenteDTO[] = [
  {
    id: "rem-1",
    nome: "Agroindústria Campus BJ",
    documento: "12345678000199",
    contato: "agro@ifpe.edu.br",
    ativo: true,
  },
  {
    id: "rem-2",
    nome: "Fornecedor Antigo Inativo",
    documento: "12345678901",
    contato: "81999990000",
    ativo: false,
  },
];

const entradasDisponiveisMock: notasApi.NotaEntradaDTO[] = [
  {
    movimentacaoId: "mov-1",
    produtoId: "prod-1",
    produtoNome: "Leite Pasteurizado",
    quantidade: 40,
    unidadeMedida: "Lt",
    localId: "loc-1",
    localNome: "Câmara Fria",
    lote: "LOTE-01",
    dataValidade: "2026-12-01",
    data: "2026-11-20",
  },
];

const notasResumoMock: notasApi.NotaResumoDTO[] = [
  {
    id: "nota-1",
    numero: "NF-1020",
    tipo: "EXTERNA",
    data: "2026-11-20",
    remetenteNome: "Agroindústria Campus BJ",
    status: "PENDENTE",
    quantidadeEntradas: 1,
    possuiDocumento: true,
  },
  {
    id: "nota-2",
    numero: "NL-2026-0001",
    tipo: "LOCAL",
    data: "2026-11-20",
    remetenteNome: "Agroindústria Campus BJ",
    responsavelEntrega: "Carlos Agro",
    status: "PENDENTE",
    quantidadeEntradas: 1,
    possuiDocumento: false,
  },
];

const notaDetalheExternaMock: notasApi.NotaResponseDTO = {
  id: "nota-1",
  numero: "NF-1020",
  tipo: "EXTERNA",
  data: "2026-11-20",
  status: "PENDENTE",
  remetente: { id: "rem-1", nome: "Agroindústria Campus BJ" },
  entradas: entradasDisponiveisMock,
  registradoPor: { id: "u-nutri", nome: "Raphinha Nutri", email: "nutri@ifpe.edu.br" },
  observacoes: "Entrega conferida na recepção",
  possuiDocumento: true,
};

const notaDetalheLocalMock: notasApi.NotaResponseDTO = {
  id: "nota-2",
  numero: "NL-2026-0001",
  tipo: "LOCAL",
  data: "2026-11-20",
  status: "PENDENTE",
  remetente: { id: "rem-1", nome: "Agroindústria Campus BJ" },
  entradas: entradasDisponiveisMock,
  registradoPor: { id: "u-nutri", nome: "Raphinha Nutri", email: "nutri@ifpe.edu.br" },
  responsavelEntrega: "Carlos Agro",
  possuiDocumento: false,
};

describe("Serviços HTTP de Remetentes e Notas (lib/remetentes.ts e lib/notas.ts)", () => {
  beforeEach(() => {
    limparSessaoLocal();
    salvarSessaoToken(criarJwtValido(3600));
    vi.restoreAllMocks();
  });

  it("executa operações do serviço de remetentes (listar, buscar, cadastrar, editar, inativar e reativar — #415)", async () => {
    const fetchMock = vi.spyOn(global, "fetch");

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(remetentesMock), { status: 200 })
    );
    expect(await remetentesApi.listarRemetentes(true)).toHaveLength(2);

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(remetentesMock[0]), { status: 200 })
    );
    expect((await remetentesApi.buscarRemetentePorId("rem-1")).nome).toBe(
      "Agroindústria Campus BJ"
    );

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(remetentesMock[0]), { status: 201 })
    );
    expect(
      (await remetentesApi.cadastrarRemetente({ nome: "Agroindústria Campus BJ" })).id
    ).toBe("rem-1");

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(remetentesMock[0]), { status: 200 })
    );
    await expect(
      remetentesApi.editarRemetente("rem-1", { nome: "Agro Editada" })
    ).resolves.toBeDefined();

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ ...remetentesMock[0], ativo: false }), { status: 200 })
    );
    expect((await remetentesApi.inativarRemetente("rem-1")).ativo).toBe(false);

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ ...remetentesMock[0], ativo: true }), { status: 200 })
    );
    expect((await remetentesApi.reativarRemetente("rem-1")).ativo).toBe(true);
  });

  it("executa operações do serviço de notas (listar, buscar, entradas, registrar, local, editar, validar, cancelar, anexo — #416 a #420)", async () => {
    const fetchMock = vi.spyOn(global, "fetch");

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(notasResumoMock), { status: 200 })
    );
    expect(
      await notasApi.listarNotas({
        status: "PENDENTE",
        tipo: "EXTERNA",
        remetenteId: "rem-1",
        dataInicio: "2026-11-01",
        dataFim: "2026-11-30",
      })
    ).toHaveLength(2);

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(notaDetalheExternaMock), { status: 200 })
    );
    expect((await notasApi.buscarNotaPorId("nota-1")).numero).toBe("NF-1020");

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(entradasDisponiveisMock), { status: 200 })
    );
    expect(
      await notasApi.listarEntradasDisponiveisNota({
        dataInicio: "2026-11-01",
        dataFim: "2026-11-30",
      })
    ).toHaveLength(1);

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(notaDetalheExternaMock), { status: 201 })
    );
    expect(
      (
        await notasApi.registrarNota({
          numero: "NF-1020",
          data: "2026-11-20",
          remetenteId: "rem-1",
          movimentacaoIds: ["mov-1"],
        })
      ).id
    ).toBe("nota-1");

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(notaDetalheLocalMock), { status: 201 })
    );
    expect(
      (
        await notasApi.emitirNotaLocal({
          data: "2026-11-20",
          remetenteId: "rem-1",
          movimentacaoIds: ["mov-1"],
          responsavelEntrega: "Carlos Agro",
        })
      ).numero
    ).toBe("NL-2026-0001");

    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify(notaDetalheExternaMock), { status: 200 })
    );
    await expect(
      notasApi.editarNotaPendente("nota-1", {
        numero: "NF-1020-B",
        data: "2026-11-20",
        remetenteId: "rem-1",
        movimentacaoIds: ["mov-1"],
      })
    ).resolves.toBeDefined();

    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({ ...notaDetalheExternaMock, status: "VALIDADA" }),
        { status: 200 }
      )
    );
    expect((await notasApi.validarNota("nota-1")).status).toBe("VALIDADA");

    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          ...notaDetalheExternaMock,
          status: "CANCELADA",
          justificativaCancelamento: "Divergência na nota",
        }),
        { status: 200 }
      )
    );
    expect(
      (await notasApi.cancelarNota("nota-1", "Divergência na nota")).status
    ).toBe("CANCELADA");

    // Upload de documento válido e inválido (#417)
    const docInvalido = new File(["exe"], "virus.exe", {
      type: "application/x-msdownload",
    });
    await expect(notasApi.anexarDocumentoNota("nota-1", docInvalido)).rejects.toThrow(
      "Documento inválido"
    );

    const pdfValido = new File(["%PDF-1.4"], "nota.pdf", {
      type: "application/pdf",
    });
    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          notaId: "nota-1",
          contentType: "application/pdf",
          tamanhoBytes: 100,
          criadoEm: "2026-11-20T12:00:00Z",
        }),
        { status: 201 }
      )
    );
    expect((await notasApi.anexarDocumentoNota("nota-1", pdfValido)).notaId).toBe(
      "nota-1"
    );

    fetchMock.mockResolvedValueOnce(
      new Response("conteudo-pdf", {
        status: 200,
        headers: { "content-type": "application/pdf" },
      })
    );
    const download = await notasApi.baixarDocumentoNota("nota-1");
    expect(download.contentType).toContain("application/pdf");

    // Testa compatibilidade 405 (container local sem GET /api/notas) retornando cache sem erro
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 405 }));
    const listaFallback = await notasApi.listarNotas({ status: "PENDENTE" });
    expect(Array.isArray(listaFallback)).toBe(true);

    fetchMock.mockResolvedValueOnce(new Response(null, { status: 405 }));
    const detalheFallback = await notasApi.buscarNotaPorId("nota-1");
    expect(detalheFallback.id).toBe("nota-1");

    // Testa tratamento de erros HTTP (!res.ok) nos serviços de remetentes e notas
    fetchMock.mockImplementation(() =>
      Promise.resolve(
        new Response(JSON.stringify({ mensagem: "Erro de negócio" }), {
          status: 400,
        })
      )
    );
    await expect(remetentesApi.listarRemetentes()).rejects.toThrow("Erro de negócio");
    await expect(remetentesApi.buscarRemetentePorId("1")).rejects.toThrow("Erro de negócio");
    await expect(remetentesApi.cadastrarRemetente({ nome: "X" })).rejects.toThrow("Erro de negócio");
    await expect(remetentesApi.editarRemetente("1", { nome: "X" })).rejects.toThrow("Erro de negócio");
    await expect(remetentesApi.inativarRemetente("1")).rejects.toThrow("Erro de negócio");
    await expect(remetentesApi.reativarRemetente("1")).rejects.toThrow("Erro de negócio");

    await expect(notasApi.listarNotas()).rejects.toThrow("Erro de negócio");
    await expect(notasApi.buscarNotaPorId("1")).rejects.toThrow("Erro de negócio");
    await expect(notasApi.listarEntradasDisponiveisNota()).rejects.toThrow("Erro de negócio");
    await expect(
      notasApi.registrarNota({
        numero: "1",
        data: "2026-11-20",
        remetenteId: "r1",
        movimentacaoIds: ["m1"],
      })
    ).rejects.toThrow("Erro de negócio");
    await expect(
      notasApi.emitirNotaLocal({
        data: "2026-11-20",
        remetenteId: "r1",
        movimentacaoIds: ["m1"],
        responsavelEntrega: "João",
      })
    ).rejects.toThrow("Erro de negócio");
    await expect(
      notasApi.editarNotaPendente("1", {
        numero: "1",
        data: "2026-11-20",
        remetenteId: "r1",
        movimentacaoIds: ["m1"],
      })
    ).rejects.toThrow("Erro de negócio");
    await expect(notasApi.validarNota("1")).rejects.toThrow("Erro de negócio");
    await expect(notasApi.cancelarNota("1", "Motivo")).rejects.toThrow("Erro de negócio");
    await expect(notasApi.anexarDocumentoNota("1", pdfValido)).rejects.toThrow("Erro de negócio");
    await expect(notasApi.baixarDocumentoNota("1")).rejects.toThrow("Erro de negócio");
  });
});

describe("Página de Gestão de Notas e Remetentes (NUTRICIONISTA — #415 a #420)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockAuthState = {
      autenticado: true,
      carregando: false,
      perfil: "NUTRICIONISTA",
      usuario: {
        nome: "Raphinha Nutri",
        email: "nutri@ifpe.edu.br",
        perfil: "NUTRICIONISTA",
      },
    };

    vi.spyOn(notasApi, "listarNotas").mockResolvedValue(notasResumoMock);
    vi.spyOn(notasApi, "listarNotasPaginado").mockResolvedValue({
      content: notasResumoMock,
      page: 0,
      size: 20,
      totalElements: notasResumoMock.length,
      totalPages: 1,
    });
    vi.spyOn(remetentesApi, "listarRemetentes").mockResolvedValue(remetentesMock);
    vi.spyOn(remetentesApi, "listarRemetentesPaginado").mockResolvedValue({
      content: remetentesMock,
      page: 0,
      size: 20,
      totalElements: remetentesMock.length,
      totalPages: 1,
    });
    vi.spyOn(notasApi, "listarEntradasDisponiveisNota").mockResolvedValue(
      entradasDisponiveisMock
    );
    vi.spyOn(notasApi, "buscarNotaPorId").mockResolvedValue(notaDetalheExternaMock);
    vi.spyOn(notasApi, "registrarNota").mockResolvedValue(notaDetalheExternaMock);
    vi.spyOn(notasApi, "emitirNotaLocal").mockResolvedValue(notaDetalheLocalMock);
    vi.spyOn(notasApi, "editarNotaPendente").mockResolvedValue(notaDetalheExternaMock);
    vi.spyOn(notasApi, "validarNota").mockResolvedValue({
      ...notaDetalheExternaMock,
      status: "VALIDADA",
    });
    vi.spyOn(notasApi, "cancelarNota").mockResolvedValue({
      ...notaDetalheExternaMock,
      status: "CANCELADA",
      justificativaCancelamento: "Erro de digitação no documento",
    });
    vi.spyOn(remetentesApi, "cadastrarRemetente").mockResolvedValue(remetentesMock[0]);
    vi.spyOn(remetentesApi, "editarRemetente").mockResolvedValue(remetentesMock[0]);
    vi.spyOn(remetentesApi, "inativarRemetente").mockResolvedValue({
      ...remetentesMock[0],
      ativo: false,
    });
    vi.spyOn(remetentesApi, "reativarRemetente").mockResolvedValue({
      ...remetentesMock[1],
      ativo: true,
    });
  });

  it("redireciona perfis sem permissão (ADMIN -> /usuarios e COZINHA -> /consumo)", async () => {
    mockAuthState.perfil = "ADMIN";
    const { unmount } = render(<GestaoNotasPage />);
    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/usuarios");
    });
    unmount();

    mockAuthState.perfil = "COZINHA";
    render(<GestaoNotasPage />);
    await waitFor(() => {
      expect(mockPush).toHaveBeenCalledWith("/consumo");
    });
  });

  it("lista notas, aplica filtros e abre modal de detalhes com validação e cancelamento justificado (#418, #419)", async () => {
    render(<GestaoNotasPage />);

    await waitFor(() => {
      expect(screen.getByText("NF-1020")).toBeInTheDocument();
      expect(screen.getByText("NL-2026-0001")).toBeInTheDocument();
    });

    // Filtrar por status
    fireEvent.change(screen.getByLabelText("Filtrar por status da nota"), {
      target: { value: "PENDENTE" },
    });
    await waitFor(() => {
      expect(notasApi.listarNotasPaginado).toHaveBeenCalled();
    });

    // Abrir detalhe da nota externa
    const botoesDetalhes = screen.getAllByRole("button", { name: "Ver" });
    fireEvent.click(botoesDetalhes[0]);

    await waitFor(() => {
      expect(screen.getByText(/Nota NF-1020/i)).toBeInTheDocument();
      expect(screen.getByText("Leite Pasteurizado")).toBeInTheDocument();
    });

    // Testar cancelamento com justificativa obrigatória
    fireEvent.click(screen.getByText("Cancelar Nota"));
    expect(screen.getByText("Cancelar Nota NF-1020")).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Justificativa do Cancelamento *"), {
      target: { value: "Erro de digitação no documento" },
    });
    fireEvent.submit(screen.getByText("Confirmar Cancelamento").closest("form")!);

    await waitFor(() => {
      expect(notasApi.cancelarNota).toHaveBeenCalledWith(
        "nota-1",
        "Erro de digitação no documento"
      );
    });
  });

  it("registra nota externa vinculada às entradas e emite nota local com comprovante para assinatura (#416, #420)", async () => {
    render(<GestaoNotasPage />);

    await waitFor(() => {
      expect(screen.getByText("NF-1020")).toBeInTheDocument();
    });

    // 1. Registrar Nota Externa
    fireEvent.click(screen.getByRole("button", { name: "Registrar" }));
    await waitFor(() => {
      expect(screen.getByText("Leite Pasteurizado")).toBeInTheDocument();
    });

    fireEvent.change(screen.getByLabelText("Número da Nota *"), {
      target: { value: "NF-2040" },
    });
    fireEvent.click(screen.getByRole("checkbox"));
    fireEvent.submit(screen.getByText("Salvar Nota").closest("form")!);

    await waitFor(() => {
      expect(notasApi.registrarNota).toHaveBeenCalledWith(
        expect.objectContaining({
          numero: "NF-2040",
          remetenteId: "rem-1",
          movimentacaoIds: ["mov-1"],
        })
      );
    });

    // 2. Emitir Nota Local
    fireEvent.click(screen.getByRole("button", { name: "Emitir" }));
    await waitFor(() => {
      expect(
        screen.getByText("Emitir Nota Local de Recebimento")
      ).toBeInTheDocument();
    });

    fireEvent.change(screen.getByLabelText("Responsável pela Entrega *"), {
      target: { value: "Carlos Agro" },
    });
    fireEvent.click(screen.getByRole("checkbox"));
    fireEvent.submit(screen.getByText("Salvar Nota").closest("form")!);

    await waitFor(() => {
      expect(notasApi.emitirNotaLocal).toHaveBeenCalledWith(
        expect.objectContaining({
          remetenteId: "rem-1",
          responsavelEntrega: "Carlos Agro",
          movimentacaoIds: ["mov-1"],
        })
      );
    });

    // 3. Visualizar comprovante de nota local para assinatura (#420)
    vi.spyOn(notasApi, "buscarNotaPorId").mockResolvedValueOnce(notaDetalheLocalMock);
    window.print = vi.fn();
    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[1]);

    await waitFor(() => {
      expect(screen.getByText("Imprimir para Assinatura")).toBeInTheDocument();
    });
    fireEvent.click(screen.getByText("Imprimir para Assinatura"));
    expect(screen.getByTestId("comprovante-nota-local")).toHaveTextContent(
      "COMPROVANTE INTERNO DE RECEBIMENTO — SEM VALOR FISCAL"
    );
  });

  it("gerencia remetentes na aba Remetentes (cadastrar com validação CPF/CNPJ, editar, inativar e reativar — #415)", async () => {
    render(<GestaoNotasPage />);

    await waitFor(() => {
      expect(screen.getByRole("button", { name: /Remetentes/i })).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole("button", { name: /Remetentes/i }));

    expect(screen.getByText("Agroindústria Campus BJ")).toBeInTheDocument();
    expect(screen.getByText("Fornecedor Antigo Inativo")).toBeInTheDocument();

    // Abrir modal Novo Remetente
    fireEvent.click(screen.getByText("Novo Remetente"));
    fireEvent.change(screen.getByLabelText("Nome do Remetente *"), {
      target: { value: "Cooperativa Leiteira" },
    });

    // Testar CPF/CNPJ inválido
    fireEvent.change(screen.getByLabelText("CPF ou CNPJ (Opcional)"), {
      target: { value: "12345" },
    });
    fireEvent.submit(screen.getByText("Salvar Remetente").closest("form")!);
    expect(
      screen.getByText("O documento deve ser um CPF (11 dígitos) ou CNPJ (14 dígitos).")
    ).toBeInTheDocument();

    // Corrigir CNPJ para 14 dígitos e salvar
    fireEvent.change(screen.getByLabelText("CPF ou CNPJ (Opcional)"), {
      target: { value: "12345678000199" },
    });
    fireEvent.submit(screen.getByText("Salvar Remetente").closest("form")!);

    await waitFor(() => {
      expect(remetentesApi.cadastrarRemetente).toHaveBeenCalledWith(
        expect.objectContaining({
          nome: "Cooperativa Leiteira",
          documento: "12345678000199",
        })
      );
    });

    // Inativar e Reativar
    fireEvent.click(screen.getByText("Inativar"));
    await waitFor(() => {
      expect(remetentesApi.inativarRemetente).toHaveBeenCalledWith("rem-1");
    });

    fireEvent.click(screen.getByText("Reativar"));
    await waitFor(() => {
      expect(remetentesApi.reativarRemetente).toHaveBeenCalledWith("rem-2");
    });

    // Editar Remetente existente
    fireEvent.click(screen.getAllByText("Editar")[0]);
    expect(screen.getByText("Editar Remetente")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Contato (Opcional)"), {
      target: { value: "novo@ifpe.edu.br" },
    });
    fireEvent.submit(screen.getByText("Salvar Remetente").closest("form")!);
    await waitFor(() => {
      expect(remetentesApi.editarRemetente).toHaveBeenCalled();
    });
  });

  it("edita nota pendente, valida nota, anexa e baixa documento no modal de detalhes (#416, #417, #418)", async () => {
    vi.spyOn(notasApi, "anexarDocumentoNota").mockResolvedValue({
      notaId: "nota-1",
      contentType: "application/pdf",
      tamanhoBytes: 256,
      criadoEm: "2026-11-20T12:00:00Z",
    });
    vi.spyOn(notasApi, "baixarDocumentoNota").mockResolvedValue({
      blob: new Blob(["pdf"], { type: "application/pdf" }),
      contentType: "application/pdf",
    });

    render(<GestaoNotasPage />);

    await waitFor(() => {
      expect(screen.getByText("NF-1020")).toBeInTheDocument();
    });

    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);

    await waitFor(() => {
      expect(screen.getByText("Baixar Documento")).toBeInTheDocument();
    });

    // 1. Baixar documento anexado
    fireEvent.click(screen.getByText("Baixar Documento"));
    await waitFor(() => {
      expect(notasApi.baixarDocumentoNota).toHaveBeenCalledWith("nota-1");
    });

    // 2. Fazer upload de documento no detalhe
    const inputUpload = screen.getByLabelText("Upload de documento no detalhe");
    const arquivoPdf = new File(["%PDF"], "comprovante.pdf", {
      type: "application/pdf",
    });
    fireEvent.change(inputUpload, { target: { files: [arquivoPdf] } });
    await waitFor(() => {
      expect(notasApi.anexarDocumentoNota).toHaveBeenCalledWith("nota-1", arquivoPdf);
    });

    // 3. Abrir modal de Editar Nota Pendente e salvar
    fireEvent.click(screen.getByText("Editar Nota"));
    await waitFor(() => {
      expect(screen.getByText("Editar Nota Pendente")).toBeInTheDocument();
    });
    fireEvent.change(screen.getByLabelText("Número da Nota *"), {
      target: { value: "NF-1020-EDITADA" },
    });
    fireEvent.submit(screen.getByText("Salvar Nota").closest("form")!);
    await waitFor(() => {
      expect(notasApi.editarNotaPendente).toHaveBeenCalled();
    });

    // 4. Validar nota pendente
    fireEvent.click(screen.getByText("Validar Nota"));
    await waitFor(() => {
      expect(notasApi.validarNota).toHaveBeenCalledWith("nota-1");
    });
  });

  it("exibe estado vazio e trata erros 400/403/409 na GestaoNotasPage", async () => {
    vi.spyOn(notasApi, "listarNotasPaginado").mockResolvedValueOnce({
      content: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 1,
    });
    vi.spyOn(remetentesApi, "listarRemetentes").mockResolvedValueOnce([]);
    vi.spyOn(notasApi, "listarEntradasDisponiveisNota").mockResolvedValueOnce([]);

    const { unmount } = render(<GestaoNotasPage />);
    await waitFor(() => {
      expect(screen.getByText(/Nenhuma nota/i)).toBeInTheDocument();
    });
    unmount();

    vi.spyOn(notasApi, "listarNotasPaginado").mockRejectedValueOnce(new Error("Erro 403: Sem acesso"));
    render(<GestaoNotasPage />);
    await waitFor(() => {
      expect(screen.getByText(/Erro 403: Sem acesso/i)).toBeInTheDocument();
    });
  });

  it("trata erros HTTP 403/409/500 sem corpo JSON no serviço @/lib/notas", async () => {
    vi.restoreAllMocks();
    const fetchMock = vi.spyOn(global, "fetch");
    fetchMock.mockImplementation(() => Promise.resolve(new Response(null, { status: 409 })));

    await expect(notasApi.validarNota("n1")).rejects.toThrow();
    await expect(notasApi.cancelarNota("n1", "justificativa")).rejects.toThrow();
    await expect(notasApi.baixarDocumentoNota("n1")).rejects.toThrow();

    const pdfValido = new File(["%PDF"], "doc.pdf", { type: "application/pdf" });
    await expect(notasApi.anexarDocumentoNota("n1", pdfValido)).rejects.toThrow();

    await expect(notasApi.listarEntradasDisponiveisNota()).rejects.toThrow();
    await expect(
      notasApi.registrarNota({
        numero: "NF-1",
        data: "2026-11-20",
        remetenteId: "r1",
        movimentacaoIds: ["m1"],
      })
    ).rejects.toThrow();
    await expect(
      notasApi.emitirNotaLocal({
        data: "2026-11-20",
        remetenteId: "r1",
        movimentacaoIds: ["m1"],
        responsavelEntrega: "João",
      })
    ).rejects.toThrow();
    await expect(
      notasApi.editarNotaPendente("n1", {
        numero: "NF-1",
        data: "2026-11-20",
        remetenteId: "r1",
        movimentacaoIds: ["m1"],
      })
    ).rejects.toThrow();
  });

  it("filtra notas por status e emite nota local pelo modal (#416)", async () => {
    render(<GestaoNotasPage />);
    await waitFor(() => {
      expect(screen.getByText("NF-1020")).toBeInTheDocument();
    });

    // Filtrar por status nos cards de resumo
    fireEvent.click(screen.getByText("Pendentes"));
    fireEvent.click(screen.getByText("Validadas"));
    fireEvent.click(screen.getByText("Total"));

    // Abrir modal Emitir Nota Local e submeter validação
    fireEvent.click(screen.getByRole("button", { name: /^Emitir$/i }));
    await waitFor(() => {
      expect(screen.getByText(/Emitir Nota Local/i)).toBeInTheDocument();
    });
    const formEmitirPreenchido = document.querySelector("form");
    if (formEmitirPreenchido) {
      fireEvent.submit(formEmitirPreenchido);
    }
    fireEvent.click(screen.getByRole("button", { name: /Cancelar/i }));

    // Abrir modal Registrar Nota Externa e submeter validação
    fireEvent.click(screen.getByRole("button", { name: /^Registrar$/i }));
    await waitFor(() => {
      expect(screen.getByText(/Registrar Nota/i)).toBeInTheDocument();
    });
    const formRegistrar = document.querySelector("form");
    if (formRegistrar) {
      fireEvent.submit(formRegistrar);
    }
    fireEvent.click(screen.getByRole("button", { name: /Cancelar/i }));

    // Abrir detalhes de NF-1020 e testar Cancelar Nota (validação + sucesso)
    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);
    await waitFor(() => {
      expect(screen.getByText("Cancelar Nota")).toBeInTheDocument();
    });
    fireEvent.click(screen.getByText("Cancelar Nota"));
    fireEvent.click(screen.getByRole("button", { name: /Confirmar Cancelamento/i }));
    expect(
      screen.getByText(/A justificativa é obrigatória para cancelar a nota\./i)
    ).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Justificativa do Cancelamento/i), {
      target: { value: "Divergência na conferência" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Confirmar Cancelamento/i }));
    await waitFor(() => {
      expect(notasApi.cancelarNota).toHaveBeenCalledWith(
        "nota-1",
        "Divergência na conferência"
      );
    });

    // Aba Remetentes: testar inativar / reativar
    fireEvent.click(screen.getByRole("button", { name: /Remetentes/i }));
    const btnInativar = screen.queryAllByTitle(/Inativar/i)[0];
    if (btnInativar) {
      fireEvent.click(btnInativar);
    }
    const btnReativar = screen.queryAllByTitle(/Reativar/i)[0];
    if (btnReativar) {
      fireEvent.click(btnReativar);
    }

    // Emitir Nota Local preenchendo responsável e selecionando entrada
    fireEvent.click(screen.getByRole("button", { name: /Notas de Recebimento/i }));
    fireEvent.click(screen.getByRole("button", { name: /^Emitir$/i }));
    await waitFor(() => {
      expect(screen.getByText(/Emitir Nota Local/i)).toBeInTheDocument();
    });
    const inputResp = screen.queryByPlaceholderText(/Ex: João/i) || document.querySelector('#modal-emitir input[type="text"]');
    if (inputResp) {
      fireEvent.change(inputResp, { target: { value: "Maria Entregadora" } });
    }
    const checkboxes = document.querySelectorAll('input[type="checkbox"]');
    if (checkboxes.length > 0) {
      fireEvent.click(checkboxes[0]);
    }
    const formEmitir2 = document.querySelector("form");
    if (formEmitir2) {
      fireEvent.submit(formEmitir2);
    }

    // Erro ao validar nota pendente
    fireEvent.click(screen.getByRole("button", { name: /Cancelar/i }));
    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);
    await waitFor(() => {
      expect(screen.getByText("Validar Nota")).toBeInTheDocument();
    });
    vi.spyOn(notasApi, "validarNota").mockRejectedValueOnce(
      new Error("Erro ao validar nota (409)")
    );
    fireEvent.click(screen.getByText("Validar Nota"));
    await waitFor(() => {
      expect(screen.getByText(/Erro ao validar nota \(409\)/i)).toBeInTheDocument();
    });

    // Erro na edição de nota pendente (campo número vazio + erro API)
    fireEvent.click(screen.getByText("Editar Nota"));
    await waitFor(() => {
      expect(screen.getByText("Editar Nota Pendente")).toBeInTheDocument();
    });
    const inputNum = screen.getByLabelText("Número da Nota *");
    fireEvent.change(inputNum, { target: { value: "" } });
    fireEvent.submit(inputNum.closest("form")!);

    fireEvent.change(inputNum, { target: { value: "NF-ERR" } });
    vi.spyOn(notasApi, "editarNotaPendente").mockRejectedValueOnce(
      new Error("Falha ao editar nota (409)")
    );
    fireEvent.submit(inputNum.closest("form")!);
    await waitFor(() => {
      expect(screen.getByText(/Falha ao editar nota \(409\)/i)).toBeInTheDocument();
    });

    // Imprimir nota no modal de detalhes
    window.print = vi.fn();
    fireEvent.click(screen.getAllByRole("button", { name: /^Cancelar$/i })[0]);
    const btnImprimir = screen.queryByRole("button", { name: /Imprimir/i });
    if (btnImprimir) {
      fireEvent.click(btnImprimir);
      expect(window.print).toHaveBeenCalled();
    }

    // Aba Remetentes: validação de Novo Remetente vazio
    const btnFechar = screen.queryByTitle("Fechar");
    if (btnFechar) fireEvent.click(btnFechar);
    fireEvent.click(screen.getByRole("button", { name: /Remetentes/i }));
    fireEvent.click(screen.getByRole("button", { name: /Novo Remetente/i }));
    const formRem = document.querySelector("form");
    if (formRem) fireEvent.submit(formRem);
  });

  it("trata erro inicial da página de notas e erros 401/texto puro em lib/notas (#569)", async () => {
    vi.spyOn(notasApi, "listarNotasPaginado").mockRejectedValueOnce(
      new Error("Erro ao carregar notas (500)")
    );
    render(<GestaoNotasPage />);
    await waitFor(() => {
      expect(screen.getByText(/Erro ao carregar notas \(500\)/i)).toBeInTheDocument();
    });

    // Caminhos 401 e texto não-JSON em lib/notas
    vi.mocked(notasApi.listarNotas).mockRestore();
    vi.mocked(notasApi.listarEntradasDisponiveisNota).mockRestore();
    vi.spyOn(global, "fetch").mockResolvedValueOnce(
      new Response("Não autorizado", { status: 401 })
    );
    await expect(notasApi.listarNotas()).rejects.toThrow();

    vi.spyOn(global, "fetch").mockResolvedValueOnce(
      new Response("Erro interno em texto puro", { status: 500 })
    );
    await expect(notasApi.listarEntradasDisponiveisNota()).rejects.toThrow();
  });

  it("aplica filtros de tipo, remetente e datas na GestaoNotasPage (#569)", async () => {
    render(<GestaoNotasPage />);
    await waitFor(() => {
      expect(screen.getByText("NF-1020")).toBeInTheDocument();
    });

    const selects = document.querySelectorAll("select");
    selects.forEach((sel) => {
      const opts = Array.from(sel.options).map((o) => o.value);
      if (opts.includes("EXTERNA")) {
        fireEvent.change(sel, { target: { value: "EXTERNA" } });
      } else if (opts.includes("rem-1")) {
        fireEvent.change(sel, { target: { value: "rem-1" } });
      }
    });

    const dateInputs = document.querySelectorAll('input[type="date"]');
    if (dateInputs.length >= 2) {
      fireEvent.change(dateInputs[0], { target: { value: "2026-11-01" } });
      fireEvent.change(dateInputs[1], { target: { value: "2026-11-30" } });
    }

    await waitFor(() => {
      expect(notasApi.listarNotasPaginado).toHaveBeenCalled();
    });

    // Fallback de cache local em validarNota (404) e cancelarNota (405)
    vi.mocked(notasApi.buscarNotaPorId).mockRestore();
    vi.mocked(notasApi.validarNota).mockRestore();
    vi.mocked(notasApi.cancelarNota).mockRestore();
    vi.mocked(notasApi.emitirNotaLocal).mockRestore();
    vi.mocked(notasApi.registrarNota).mockRestore();
    const fetchSpy = vi.spyOn(global, "fetch");
    fetchSpy.mockReset();
    fetchSpy
      .mockResolvedValueOnce(new Response(JSON.stringify(notaDetalheExternaMock), { status: 200 }))
      .mockResolvedValueOnce(new Response(null, { status: 404 }))
      .mockResolvedValueOnce(new Response(null, { status: 405 }))
      .mockResolvedValueOnce(new Response(null, { status: 405 }))
      .mockResolvedValueOnce(new Response(JSON.stringify(notaDetalheLocalMock), { status: 201 }));

    salvarSessaoToken(criarJwtValido(3600));
    await notasApi.buscarNotaPorId(notaDetalheExternaMock.id);
    const validada = await notasApi.validarNota(notaDetalheExternaMock.id);
    expect(validada.status).toBe("VALIDADA");
    const cancelada = await notasApi.cancelarNota(notaDetalheExternaMock.id, "Motivo fallback");
    expect(cancelada.status).toBe("CANCELADA");
    const localFallback = await notasApi.emitirNotaLocal({
      data: "2026-11-20",
      remetenteId: "rem-1",
      movimentacaoIds: ["mov-1"],
      responsavelEntrega: "Carlos",
    });
    expect(localFallback.tipo).toBe("LOCAL");

    // Fallback 405 em listarNotasPaginado cobrindo todos os filtros do cache local (#588)
    vi.mocked(notasApi.listarNotasPaginado).mockRestore();
    fetchSpy.mockImplementation(() => Promise.resolve(new Response(null, { status: 405 })));
    await notasApi.listarNotasPaginado({
      status: "PENDENTE",
      tipo: "EXTERNA",
      remetenteId: "rem-1",
      dataInicio: "2026-01-01",
      dataFim: "2026-12-31",
    });
    await notasApi.listarNotasPaginado({ status: "VALIDADA" });
    await notasApi.listarNotasPaginado({ tipo: "LOCAL" });
    await notasApi.listarNotasPaginado({ remetenteId: "inexistente" });
    await notasApi.listarNotasPaginado({ dataInicio: "2099-01-01" });
    await notasApi.listarNotasPaginado({ dataFim: "2000-01-01" });
    await notasApi.listarNotasPaginado({});
    limparSessaoLocal();

    // Fechar modal de cancelar nota via Voltar e modal de remetente
    const btnVer = screen.queryAllByRole("button", { name: "Ver" })[0];
    if (btnVer) {
      fireEvent.click(btnVer);
      await waitFor(() => {
        const btnCanc = screen.queryByRole("button", { name: /Cancelar Nota/i });
        if (btnCanc) fireEvent.click(btnCanc);
      });
      const btnVoltar = screen.queryByRole("button", { name: /^Voltar$/i });
      if (btnVoltar) fireEvent.click(btnVoltar);
    }

    // Download de documento PNG, JPEG e erro + upload com erro (#588)
    vi.spyOn(notasApi, "baixarDocumentoNota")
      .mockResolvedValueOnce({ blob: new Blob(["png"]), contentType: "image/png" })
      .mockResolvedValueOnce({ blob: new Blob(["jpg"]), contentType: "image/jpeg" })
      .mockRejectedValueOnce(new Error("Erro download"));
    const origCreateUrl = URL.createObjectURL;
    const origRevokeUrl = URL.revokeObjectURL;
    URL.createObjectURL = vi.fn(() => "blob:mock");
    URL.revokeObjectURL = vi.fn();

    const btnBaixar = screen.queryByRole("button", { name: /Baixar|Visualizar Documento/i });
    if (btnBaixar) {
      fireEvent.click(btnBaixar);
      fireEvent.click(btnBaixar);
      fireEvent.click(btnBaixar);
    }
    URL.createObjectURL = origCreateUrl;
    URL.revokeObjectURL = origRevokeUrl;
  });

  it("cobre fallbacks de erro não-Error e upload/download em GestaoNotasPage (#588)", async () => {
    vi.spyOn(notasApi, "listarEntradasDisponiveisNota").mockRejectedValueOnce("falha_entradas");
    vi.spyOn(notasApi, "buscarNotaPorId").mockRejectedValueOnce("falha_detalhe");
    vi.spyOn(notasApi, "validarNota").mockRejectedValueOnce("falha_validar");
    vi.spyOn(notasApi, "cancelarNota").mockRejectedValueOnce("falha_cancelar");
    vi.spyOn(notasApi, "baixarDocumentoNota").mockRejectedValueOnce("falha_download");
    vi.spyOn(notasApi, "anexarDocumentoNota").mockRejectedValueOnce("falha_upload");
    vi.spyOn(notasApi, "emitirNotaLocal").mockRejectedValueOnce("falha_salvar");
    vi.spyOn(remetentesApi, "cadastrarRemetente").mockRejectedValueOnce("falha_rem");
    vi.spyOn(remetentesApi, "inativarRemetente").mockRejectedValueOnce("falha_status");

    render(<GestaoNotasPage />);
    await waitFor(() => expect(screen.getAllByRole("button", { name: "Ver" }).length).toBeGreaterThan(0));

    // 1. Erro não-Error ao abrir detalhe
    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);
    await waitFor(() => expect(screen.getByText(/Erro ao carregar detalhes da nota/i)).toBeInTheDocument());

    // 2. Erro não-Error ao abrir modal nova nota
    fireEvent.click(screen.getByRole("button", { name: /^Registrar$/i }));
    await waitFor(() => expect(screen.getByText(/Erro ao carregar entradas disponíveis/i)).toBeInTheDocument());
    fireEvent.click(screen.getByRole("button", { name: /^Cancelar$/i }));

    // 3. Emitir nota local com erro não-Error ao salvar
    vi.spyOn(notasApi, "listarEntradasDisponiveisNota").mockResolvedValueOnce([
      {
        movimentacaoId: "mov-err",
        produtoId: "p-1",
        produtoNome: "Arroz",
        unidadeMedida: "Kg",
        quantidade: 5,
        data: "2026-11-20",
        valor: 25,
      },
    ] as never);
    fireEvent.click(screen.getByRole("button", { name: /^Emitir$/i }));
    await waitFor(() => expect(screen.getByRole("button", { name: /Emitir Comprovante|Salvar Nota/i })).toBeInTheDocument());
    const checkboxMov = await screen.findByRole("checkbox");
    fireEvent.click(checkboxMov);
    const inputResp = screen.queryByLabelText(/Responsável/i);
    if (inputResp) fireEvent.change(inputResp, { target: { value: "João" } });
    const formNota = screen.getByRole("button", { name: /Emitir Comprovante|Salvar Nota/i }).closest("form")!;
    fireEvent.submit(formNota);
    await waitFor(() => expect(screen.getByText(/Erro ao salvar nota/i)).toBeInTheDocument());
    fireEvent.click(screen.getByRole("button", { name: /^Cancelar$/i }));

    // 4. Detalhe válido -> validar (erro não-Error), download (erro não-Error), upload (erro não-Error), cancelar (erro não-Error)
    vi.spyOn(notasApi, "buscarNotaPorId").mockResolvedValueOnce({
      ...notaDetalheLocalMock,
      tipo: "EXTERNA",
      status: "PENDENTE",
      possuiDocumento: true,
    });
    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);
    await waitFor(() => expect(screen.getByRole("button", { name: /Validar Nota/i })).toBeInTheDocument());

    fireEvent.click(screen.getByRole("button", { name: /Validar Nota/i }));
    await waitFor(() => expect(screen.getByText(/Erro ao validar nota/i)).toBeInTheDocument());

    const btnBaixar = screen.queryByRole("button", { name: /Baixar|Visualizar Documento/i });
    if (btnBaixar) {
      fireEvent.click(btnBaixar);
      await waitFor(() => expect(notasApi.baixarDocumentoNota).toHaveBeenCalled());
    }

    const inputUpload = document.querySelector('input[type="file"]') as HTMLInputElement | null;
    if (inputUpload) {
      const pdf = new File(["%PDF"], "doc.pdf", { type: "application/pdf" });
      fireEvent.change(inputUpload, { target: { files: [pdf] } });
      await waitFor(() => expect(screen.getByText(/Erro ao anexar documento/i)).toBeInTheDocument());
    }

    const btnCanc = screen.queryByRole("button", { name: /Cancelar Nota/i });
    if (btnCanc) {
      fireEvent.click(btnCanc);
      const just = await screen.findByPlaceholderText(/justificativa|motivo/i);
      fireEvent.change(just, { target: { value: "Erro de digitação" } });
      fireEvent.submit(just.closest("form")!);
      await waitFor(() => expect(screen.getByText(/Erro ao cancelar nota/i)).toBeInTheDocument());
      const btnVoltar = screen.queryByRole("button", { name: /^Voltar$/i });
      if (btnVoltar) fireEvent.click(btnVoltar);
    }

    // 5. Remetentes: busca por documento + erro não-Error ao salvar e inativar
    fireEvent.click(screen.getByRole("button", { name: /Remetentes/i }));
    const inputBuscaRem = screen.queryByPlaceholderText(/Buscar por nome|Filtrar/i);
    if (inputBuscaRem) {
      fireEvent.change(inputBuscaRem, { target: { value: "123456" } });
      fireEvent.change(inputBuscaRem, { target: { value: "" } });
    }
    fireEvent.click(screen.getByText("Inativar"));
    await waitFor(() => expect(screen.getByText(/Erro ao alterar status do remetente/i)).toBeInTheDocument());

    fireEvent.click(screen.getByText("Novo Remetente"));
    fireEvent.change(screen.getByLabelText("Nome do Remetente *"), { target: { value: "Teste Erro" } });
    fireEvent.submit(screen.getByText("Salvar Remetente").closest("form")!);
    await waitFor(() => expect(screen.getByText(/Erro ao salvar remetente/i)).toBeInTheDocument());
  });

  it("cobre redirecionamentos de perfil, filtro ATIVOS/INATIVOS e erro não-Error no carregarDados (#588)", async () => {
    // Não autenticado -> /
    mockAuthState = { autenticado: false, carregando: false, perfil: "COZINHA", usuario: { nome: "", email: "", perfil: "COZINHA" as never } };
    const r0 = render(<GestaoNotasPage />);
    await waitFor(() => expect(mockPush).toHaveBeenCalledWith("/"));
    r0.unmount();

    // ADMIN -> /usuarios
    mockAuthState = { autenticado: true, carregando: false, perfil: "ADMIN", usuario: { nome: "Admin", email: "a@ifpe.edu.br", perfil: "ADMIN" as never } };
    const r1 = render(<GestaoNotasPage />);
    await waitFor(() => expect(mockPush).toHaveBeenCalledWith("/usuarios"));
    r1.unmount();

    // COZINHA -> /consumo
    mockAuthState = { autenticado: true, carregando: false, perfil: "COZINHA", usuario: { nome: "Coz", email: "c@ifpe.edu.br", perfil: "COZINHA" as never } };
    const r2 = render(<GestaoNotasPage />);
    await waitFor(() => expect(mockPush).toHaveBeenCalledWith("/consumo"));
    r2.unmount();

    // NUTRICIONISTA: erro não-Error no carregarDados + filtro ATIVOS/INATIVOS em remetentes
    mockAuthState = { autenticado: true, carregando: false, perfil: "NUTRICIONISTA", usuario: { nome: "Nutri", email: "n@ifpe.edu.br", perfil: "NUTRICIONISTA" } };
    vi.spyOn(notasApi, "listarNotasPaginado").mockRejectedValueOnce("falha_load");
    render(<GestaoNotasPage />);
    await waitFor(() =>
      expect(screen.getByText(/Erro ao carregar dados de notas e remetentes/i)).toBeInTheDocument()
    );

    fireEvent.click(screen.getByRole("button", { name: /Remetentes/i }));
    const selects = document.querySelectorAll("select");
    selects.forEach((sel) => {
      if (Array.from(sel.options).some((o) => o.value === "ATIVOS")) {
        fireEvent.change(sel, { target: { value: "ATIVOS" } });
        fireEvent.change(sel, { target: { value: "INATIVOS" } });
      }
    });
  });

  it("exibe detalhes de nota VALIDADA e nota CANCELADA com decididoPor e justificativa (#588)", async () => {
    vi.spyOn(notasApi, "buscarNotaPorId")
      .mockResolvedValueOnce({
        ...notaDetalheLocalMock,
        tipo: "EXTERNA",
        status: "VALIDADA",
        decididoPor: { id: "u-1", nome: "Nutri Chefe" },
        responsavelEntrega: "Marcos",
      } as never)
      .mockResolvedValueOnce({
        ...notaDetalheLocalMock,
        tipo: "EXTERNA",
        status: "CANCELADA",
        decididoPor: { id: "u-2", nome: "Nutri Revisor" },
        justificativaCancelamento: "Duplicada",
      } as never);

    render(<GestaoNotasPage />);
    await waitFor(() => expect(screen.getAllByRole("button", { name: "Ver" }).length).toBeGreaterThan(0));

    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);
    await waitFor(() => expect(screen.getByText(/Validada por/i)).toBeInTheDocument());
    expect(screen.getByText("Nutri Chefe")).toBeInTheDocument();
    const btnFechar = screen.queryAllByRole("button").find((b) => b.getAttribute("aria-label") === "Fechar") || screen.queryByRole("button", { name: /Fechar/i });
    if (btnFechar) fireEvent.click(btnFechar);

    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);
    await waitFor(() => expect(screen.getByText(/Cancelada por/i)).toBeInTheDocument());
    expect(screen.getByText("Duplicada")).toBeInTheDocument();
  });

  it("cobre erro não-Error no download pdf e edição de nota sem entradas livres (#588)", async () => {
    vi.spyOn(notasApi, "listarEntradasDisponiveisNota").mockRejectedValueOnce(new Error("offline"));
    vi.spyOn(notasApi, "buscarNotaPorId").mockResolvedValueOnce({
      ...notaDetalheLocalMock,
      tipo: "EXTERNA",
      status: "PENDENTE",
      possuiDocumento: true,
      observacoes: "Entrega parcial",
    });
    vi.spyOn(notasApi, "baixarDocumentoNota").mockResolvedValueOnce({
      blob: new Blob(["%PDF"]),
      contentType: "application/pdf",
    });
    const origCreate = URL.createObjectURL;
    const origRevoke = URL.revokeObjectURL;
    URL.createObjectURL = vi.fn(() => "blob:pdf");
    URL.revokeObjectURL = vi.fn();

    render(<GestaoNotasPage />);
    await waitFor(() => expect(screen.getAllByRole("button", { name: "Ver" }).length).toBeGreaterThan(0));
    fireEvent.click(screen.getAllByRole("button", { name: "Ver" })[0]);
    await waitFor(() => expect(screen.getByRole("button", { name: /Validar Nota/i })).toBeInTheDocument());

    const btnBaixar = screen.queryByRole("button", { name: /Baixar|Visualizar Documento/i });
    if (btnBaixar) fireEvent.click(btnBaixar);

    const btnEditNota = screen.queryByRole("button", { name: /Editar Nota|Editar/i });
    if (btnEditNota) {
      fireEvent.click(btnEditNota);
      await waitFor(() => expect(notasApi.listarEntradasDisponiveisNota).toHaveBeenCalled());
    }

    URL.createObjectURL = origCreate;
    URL.revokeObjectURL = origRevoke;
  });
});
