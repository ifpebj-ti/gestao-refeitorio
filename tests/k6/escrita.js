// Registro de estoque (#567): cada iteração faz uma entrada e uma saída menor no mesmo produto e local.
// A saída só passa com saldo, então o teste também exercita a trava de saldo por produto e local (#475).
import http from 'k6/http';
import { check, fail, sleep } from 'k6';
import { cabecalhos, login } from './lib/auth.js';
import { BASE_URL, opcoes } from './lib/config.js';
import { resumo } from './lib/resumo.js';

const ENTRADA = 'POST /api/movimentacoes/entrada';
const SAIDA = 'POST /api/movimentacoes/saida';

export const options = opcoes([ENTRADA, SAIDA]);

// Busca uma vez os IDs que as movimentações usam; fica fora da medição.
export function setup() {
  const token = login('carga-01@carga.invalid');
  if (!token) {
    fail('login de carga-01 falhou: confira se o usuarios-carga.sql foi aplicado');
  }
  const opcoesGet = { headers: cabecalhos(token), tags: { endpoint: 'setup' } };
  const produtos = http.get(`${BASE_URL}/api/produtos`, opcoesGet).json();
  const locais = http.get(`${BASE_URL}/api/locais-armazenamento`, opcoesGet).json();
  if (!produtos.length || !locais.length) {
    fail('sem produtos ou locais cadastrados no banco do teste');
  }
  return { produtos: produtos.map((p) => p.id), locais: locais.map((l) => l.id) };
}

const sortear = (lista) => lista[Math.floor(Math.random() * lista.length)];

export default function (dados) {
  const hoje = new Date().toISOString().slice(0, 10);
  const validade = new Date(Date.now() + 90 * 24 * 3600 * 1000).toISOString().slice(0, 10);
  const produtoId = sortear(dados.produtos);
  const localId = sortear(dados.locais);

  const entrada = http.post(`${BASE_URL}/api/movimentacoes/entrada`, JSON.stringify({
    produtoId, localId, quantidade: 10, data: hoje, origem: 'EXTERNA', valor: 25.5, dataValidade: validade,
  }), { headers: cabecalhos(), tags: { endpoint: ENTRADA } });
  check(entrada, { [`${ENTRADA}: status 201`]: (r) => r.status === 201 });

  const saida = http.post(`${BASE_URL}/api/movimentacoes/saida`, JSON.stringify({
    produtoId, localId, quantidade: 4, data: hoje, tipoSaida: 'CONSUMO',
  }), { headers: cabecalhos(), tags: { endpoint: SAIDA } });
  check(saida, { [`${SAIDA}: status 201`]: (r) => r.status === 201 });

  sleep(1);
}

export const handleSummary = resumo('escrita');
