import http from 'k6/http';
import { check, fail } from 'k6';
import { BASE_URL, SENHA, TOTAL_USUARIOS } from './config.js';

// Cada VU usa a própria conta (carga-01, carga-02, ...): o limite de requisições e a auditoria são por usuário.
export function emailDoVu() {
  const numero = ((__VU - 1) % TOTAL_USUARIOS) + 1;
  return `carga-${String(numero).padStart(2, '0')}@carga.invalid`;
}

export function login(email = emailDoVu()) {
  const resposta = http.post(
    `${BASE_URL}/api/auth/local`,
    JSON.stringify({ email, senha: SENHA }),
    { headers: { 'Content-Type': 'application/json' }, tags: { endpoint: 'POST /api/auth/local' } },
  );
  const ok = check(resposta, {
    'login: status 200': (r) => r.status === 200,
    'login: devolve o token': (r) => r.status === 200 && Boolean(r.json('token')),
  });
  return ok ? resposta.json('token') : null;
}

// O token é guardado por VU: o login acontece uma vez, e não a cada iteração (só o login.js mede o login).
let tokenDoVu = null;

export function tokenDoVuAtual() {
  if (!tokenDoVu) {
    tokenDoVu = login();
    if (!tokenDoVu) {
      fail(`login de ${emailDoVu()} falhou: confira se o usuarios-carga.sql foi aplicado`);
    }
  }
  return tokenDoVu;
}

// Com Bearer, o backend não exige CSRF: o k6 não precisa do cookie nem do X-XSRF-TOKEN.
export function cabecalhos(token = tokenDoVuAtual()) {
  return { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };
}
