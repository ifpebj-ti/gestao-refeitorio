import { NextRequest, NextResponse } from "next/server";

export const ROTAS_PUBLICAS = ["/", "/login", "/tv", "/tv/refeitorio"];

export const PREFIXOS_ROTAS_PROTEGIDAS = [
  "/usuarios",
  "/admin",
  "/estoque",
  "/cardapio",
  "/cardapio-tv",
  "/relatorios",
  "/consumo",
  "/alertas",
  "/notas",
];

export function isRotaProtegida(pathname: string): boolean {
  if (ROTAS_PUBLICAS.includes(pathname) || pathname.startsWith("/tv/")) {
    return false;
  }
  return PREFIXOS_ROTAS_PROTEGIDAS.some(
    (prefixo) => pathname === prefixo || pathname.startsWith(`${prefixo}/`)
  );
}

export function gerarNonce(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  let bin = "";
  bytes.forEach((b) => {
    bin += String.fromCharCode(b);
  });
  return btoa(bin);
}

export function construirCspHeader(
  nonce: string,
  isDev = process.env.NODE_ENV === "development"
): string {
  const scriptSrc = [
    "'self'",
    `'nonce-${nonce}'`,
    "'strict-dynamic'",
    ...(isDev ? ["'unsafe-eval'"] : []),
    "https://accounts.google.com",
  ].join(" ");

  return [
    "default-src 'self'",
    `script-src ${scriptSrc}`,
    "style-src 'self' 'unsafe-inline' https://accounts.google.com",
    "img-src 'self' data: blob: https:",
    "font-src 'self' data:",
    "connect-src 'self' https: http://localhost:* ws: wss:",
    "frame-src 'self' https://accounts.google.com",
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'",
    "frame-ancestors 'none'",
  ].join("; ");
}

export function middleware(request: NextRequest) {
  const { pathname } = request.nextUrl;
  const nonce = gerarNonce();
  const csp = construirCspHeader(nonce);

  const requestHeaders = new Headers(request.headers);
  requestHeaders.set("x-nonce", nonce);
  requestHeaders.set("Content-Security-Policy", csp);

  if (isRotaProtegida(pathname)) {
    const tokenCookie = request.cookies.get("token")?.value;
    const authSessionCookie = request.cookies.get("auth_session")?.value;

    if (!tokenCookie && !authSessionCookie) {
      const loginUrl = new URL("/", request.url);
      const redirectResponse = NextResponse.redirect(loginUrl);
      redirectResponse.headers.set("Content-Security-Policy", csp);
      return redirectResponse;
    }
  }

  const response = NextResponse.next({
    request: {
      headers: requestHeaders,
    },
  });
  response.headers.set("Content-Security-Policy", csp);
  return response;
}

export const config = {
  matcher: [
    {
      source:
        "/((?!api|_next/static|_next/image|favicon.ico|.*\\.(?:png|jpg|jpeg|svg|ico|webp)$).*)",
      missing: [
        { type: "header", key: "next-router-prefetch" },
        { type: "header", key: "purpose", value: "prefetch" },
      ],
    },
  ],
};
