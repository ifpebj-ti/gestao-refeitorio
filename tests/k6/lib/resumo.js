import { CENARIO } from './config.js';

const DIRETORIO_RESULTADOS = __ENV.K6_RESULTS_DIR || '/scripts/resultados';

const ms = (valor) => (valor === undefined ? '-' : `${valor.toFixed(1)} ms`);
const pct = (valor) => (valor === undefined ? '-' : `${(valor * 100).toFixed(2)}%`);

// Linha da tabela do docs/TESTES_CARGA.md para uma métrica de duração (geral ou de um endpoint).
function linha(nome, metrica) {
  const v = metrica ? metrica.values : {};
  return `${nome.padEnd(48)} med ${ms(v.med).padStart(10)}  p95 ${ms(v['p(95)']).padStart(10)}  `
    + `p99 ${ms(v['p(99)']).padStart(10)}  max ${ms(v.max).padStart(10)}`;
}

/**
 * Grava o resumo completo em JSON (anexado à issue) e mostra no terminal só o que vai para o documento.
 * Sem biblioteca remota: o script não baixa código de terceiros na hora de rodar.
 */
export function resumo(nomeScript) {
  return (dados) => {
    const m = dados.metrics;
    const porEndpoint = Object.keys(m)
      .filter((nome) => nome.startsWith('http_req_duration{endpoint:'))
      .sort()
      .map((nome) => linha(`  ${nome.slice('http_req_duration{endpoint:'.length, -1)}`, m[nome]));
    const thresholds = Object.entries(m)
      .filter(([, metrica]) => metrica.thresholds)
      .flatMap(([nome, metrica]) => Object.entries(metrica.thresholds)
        .map(([regra, r]) => `  ${r.ok ? 'OK   ' : 'FALHA'} ${nome}: ${regra}`));

    const texto = [
      '',
      `== ${nomeScript} | cenário ${CENARIO} ==`,
      `Requisições: ${m.http_reqs ? m.http_reqs.values.count : 0} `
        + `(${m.http_reqs ? m.http_reqs.values.rate.toFixed(1) : 0} req/s) | `
        + `VUs máx: ${m.vus_max ? m.vus_max.values.max : '-'} | `
        + `erro HTTP: ${pct(m.http_req_failed && m.http_req_failed.values.rate)} | `
        + `checks: ${pct(m.checks && m.checks.values.rate)}`,
      linha('Todas as requisições', m.http_req_duration),
      ...porEndpoint,
      'Limites:',
      ...thresholds,
      '',
    ].join('\n');

    return {
      [`${DIRETORIO_RESULTADOS}/${nomeScript}-${CENARIO}.json`]: JSON.stringify(dados, null, 2),
      stdout: texto,
    };
  };
}
