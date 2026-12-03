// Leituras mais usadas pela nutricionista e pela cozinha (#567): catálogo, histórico e relatório do mês.
import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { cabecalhos } from './lib/auth.js';
import { BASE_URL, opcoes } from './lib/config.js';
import { resumo } from './lib/resumo.js';

const PRODUTOS = 'GET /api/produtos';
const HISTORICO = 'GET /api/movimentacoes';
const RELATORIO = 'GET /api/relatorios/mensal';

export const options = opcoes([PRODUTOS, HISTORICO, RELATORIO]);

function mesAtual() {
  const hoje = new Date();
  const inicio = new Date(Date.UTC(hoje.getUTCFullYear(), hoje.getUTCMonth(), 1));
  const fim = new Date(Date.UTC(hoje.getUTCFullYear(), hoje.getUTCMonth() + 1, 0));
  return { inicio: inicio.toISOString().slice(0, 10), fim: fim.toISOString().slice(0, 10) };
}

function get(caminho, endpoint) {
  const resposta = http.get(`${BASE_URL}${caminho}`, { headers: cabecalhos(), tags: { endpoint } });
  check(resposta, { [`${endpoint}: status 200`]: (r) => r.status === 200 });
}

export default function () {
  const { inicio, fim } = mesAtual();
  group('catálogo', () => get('/api/produtos', PRODUTOS));
  group('histórico', () => get('/api/movimentacoes?page=0&size=20', HISTORICO));
  group('relatório', () => get(`/api/relatorios/mensal?dataInicio=${inicio}&dataFim=${fim}`, RELATORIO));
  sleep(1);
}

export const handleSummary = resumo('leitura');
