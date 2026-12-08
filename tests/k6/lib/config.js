// Configuração comum dos testes de carga (#567).
export const BASE_URL = __ENV.BASE_URL || 'http://host.docker.internal:8080';
export const SENHA = __ENV.K6_SENHA || 'CargaK6-somente-local';
export const CENARIO = __ENV.K6_CENARIO || 'smoke';

// 60 usuários criados por usuarios-carga.sql: um por VU até o pico.
export const TOTAL_USUARIOS = 60;

const CENARIOS = {
  smoke: { executor: 'constant-vus', vus: 1, duration: '30s' },
  carga: {
    executor: 'ramping-vus',
    startVUs: 0,
    stages: [
      { duration: '1m', target: 20 },
      { duration: '5m', target: 20 },
      { duration: '30s', target: 0 },
    ],
  },
  pico: {
    executor: 'ramping-vus',
    startVUs: 0,
    stages: [
      { duration: '30s', target: 60 },
      { duration: '1m', target: 60 },
      { duration: '30s', target: 0 },
    ],
  },
};

// Os limites nunca interrompem a execução: no pico eles são referência, e o objetivo é ver onde o tempo degrada.
// Cada endpoint ganha o próprio limite porque o k6 só separa a métrica por tag quando ela tem threshold.
export function opcoes(endpoints = []) {
  if (!CENARIOS[CENARIO]) {
    throw new Error(`K6_CENARIO inválido: ${CENARIO}. Use smoke, carga ou pico.`);
  }
  const porEndpoint = Object.fromEntries(
    endpoints.map((endpoint) => [`http_req_duration{endpoint:${endpoint}}`, ['p(95)<500']]),
  );
  return {
    scenarios: { [CENARIO]: CENARIOS[CENARIO] },
    thresholds: {
      http_req_failed: ['rate<0.01'],
      http_req_duration: ['p(95)<500'],
      checks: ['rate>0.99'],
      ...porEndpoint,
    },
    summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
  };
}
