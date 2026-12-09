#!/usr/bin/env node

import { readFile, readdir, writeFile } from 'node:fs/promises';
import path from 'node:path';

const resultsDir = path.resolve(process.argv[2] || 'tests/k6/resultados');
const outputFile = path.resolve(process.argv[3] || path.join(resultsDir, 'relatorio.md'));

const number = (value, fallback = 0) => Number.isFinite(Number(value)) ? Number(value) : fallback;
const fixed = (value, digits = 1) => number(value).toFixed(digits);
const percent = (value) => `${fixed(number(value) * 100, 2)}%`;

function metric(data, name) {
  return data.metrics?.[name]?.values || {};
}

function thresholdsOk(data) {
  const thresholdMetrics = Object.values(data.metrics || {}).filter((item) => item.thresholds);
  return thresholdMetrics.every((item) => Object.values(item.thresholds).every((threshold) => threshold.ok));
}

function toMiB(value) {
  const match = String(value).trim().match(/^([0-9.]+)\s*(B|KiB|MiB|GiB|TiB)$/i);
  if (!match) return 0;
  const factors = { b: 1 / 1024 / 1024, kib: 1 / 1024, mib: 1, gib: 1024, tib: 1024 * 1024 };
  return number(match[1]) * factors[match[2].toLowerCase()];
}

async function loadK6Results() {
  const files = (await readdir(resultsDir)).filter((file) => file.endsWith('.json')).sort();
  return Promise.all(files.map(async (file) => ({
    file,
    data: JSON.parse(await readFile(path.join(resultsDir, file), 'utf8')),
  })));
}

async function loadResources() {
  try {
    const lines = (await readFile(path.join(resultsDir, 'recursos.csv'), 'utf8')).trim().split(/\r?\n/).slice(1);
    const grouped = new Map();
    for (const line of lines) {
      if (!line.trim()) continue;
      const [timestamp, run, container, cpuText, memoryText, memoryPercent] = line.split('|');
      if (!memoryPercent) continue;
      const [memoryUsage, memoryLimit = 'desconhecido'] = memoryText.split('/').map((item) => item.trim());
      const key = `${run}|${container}`;
      const current = grouped.get(key) || { run, container, cpu: [], memory: [], memoryPercent: [], timestamp: [] };
      current.cpu.push(number(cpuText.replace(/%/g, '')));
      current.memory.push(toMiB(memoryUsage));
      current.memoryPercent.push(number(memoryPercent.replace(/%/g, '')));
      current.timestamp.push(timestamp);
      current.memoryLimit = memoryLimit;
      grouped.set(key, current);
    }
    return [...grouped.values()];
  } catch (error) {
    if (error.code === 'ENOENT') return [];
    throw error;
  }
}

const results = await loadK6Results();
const resources = await loadResources();
let metadata = '';
try {
  metadata = await readFile(path.join(resultsDir, 'execucao.txt'), 'utf8');
} catch (error) {
  if (error.code !== 'ENOENT') throw error;
}

const resultRows = results.map(({ file, data }) => {
  const requests = metric(data, 'http_reqs');
  const duration = metric(data, 'http_req_duration');
  const failed = metric(data, 'http_req_failed');
  const checks = metric(data, 'checks');
  return `| ${file.replace('.json', '')} | ${number(requests.count)} | ${fixed(requests.rate)} | ${fixed(duration['p(95)'])} ms | ${fixed(duration['p(99)'])} ms | ${percent(failed.rate)} | ${percent(checks.rate)} | ${thresholdsOk(data) ? 'OK' : 'FALHOU'} |`;
});

const resourceRows = resources.map((item) => {
  const average = (values) => values.length ? values.reduce((sum, value) => sum + value, 0) / values.length : 0;
  return `| ${item.run} | ${item.container} | ${fixed(average(item.cpu))}% | ${fixed(Math.max(...item.cpu))}% | ${fixed(average(item.memory))} MiB | ${fixed(Math.max(...item.memory))} MiB | ${fixed(Math.max(...item.memoryPercent))}% |`;
});

const bottlenecks = [];
for (const { file, data } of results) {
  const duration = metric(data, 'http_req_duration');
  const failed = metric(data, 'http_req_failed');
  if (number(duration['p(95)']) >= 500) bottlenecks.push(`- ${file}: latência p95 de ${fixed(duration['p(95)'])} ms, acima do limite de 500 ms.`);
  if (number(failed.rate) >= 0.01) bottlenecks.push(`- ${file}: taxa de erros HTTP de ${percent(failed.rate)}, acima do limite de 1%.`);
}
for (const item of resources) {
  if (Math.max(...item.cpu) >= 90) bottlenecks.push(`- ${item.run}/${item.container}: pico de CPU de ${fixed(Math.max(...item.cpu))}%; correlacionar com a latência do mesmo cenário.`);
}
if (!bottlenecks.length) bottlenecks.push('- Nenhum limite de latência, erro ou CPU foi excedido nas amostras coletadas.');

const report = `# Relatório de testes de carga com k6

## Execução

\`\`\`text
${metadata.trim() || 'Metadados de execução não informados.'}
\`\`\`

## Desempenho

| Fluxo/cenário | Requisições | req/s | p95 | p99 | Erros HTTP | Checks | Thresholds |
|---|---:|---:|---:|---:|---:|---:|---|
${resultRows.join('\n') || '| Sem resultados k6 | 0 | 0 | - | - | - | - | FALHOU |'}

## Recursos dos containers

| Fluxo/cenário | Container | CPU média | CPU máxima | Memória média | Memória máxima | Memória máxima (%) |
|---|---|---:|---:|---:|---:|---:|
${resourceRows.join('\n') || '| Sem amostras | - | - | - | - | - | - |'}

## Gargalos e oportunidades de melhoria

${bottlenecks.join('\n')}

## Critérios

- Latência p95 geral e por endpoint abaixo de 500 ms.
- Taxa de erros HTTP abaixo de 1%.
- Mais de 99% dos checks aprovados.
- O cenário de pico é diagnóstico e pode exceder os thresholds sem invalidar a execução.
`;

await writeFile(outputFile, report, 'utf8');
console.log(`Relatório gerado em ${outputFile}`);
