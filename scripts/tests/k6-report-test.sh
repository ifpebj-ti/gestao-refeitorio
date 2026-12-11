#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly test_dir="$(mktemp -d)"
trap 'rm -rf "$test_dir"' EXIT

cat > "${test_dir}/leitura-smoke.json" <<'JSON'
{
  "metrics": {
    "http_reqs": {"values": {"count": 120, "rate": 4}},
    "http_req_duration": {"values": {"p(95)": 620, "p(99)": 800, "max": 900}, "thresholds": {"p(95)<500": {"ok": false}}},
    "http_req_failed": {"values": {"rate": 0}},
    "checks": {"values": {"rate": 1}}
  }
}
JSON

cat > "${test_dir}/recursos.csv" <<'CSV'
timestamp|fluxo_cenario|container|cpu_percent|memory_usage_and_limit|memory_percent
2026-12-08T12:00:00Z|leitura-smoke|backend|25.0%|256MiB / 2GiB|12.5%
2026-12-08T12:00:02Z|leitura-smoke|backend|95.0%|300MiB / 2GiB|14.7%
CSV

printf 'cenario=smoke\n' > "${test_dir}/execucao.txt"
node "${project_dir}/scripts/generate-k6-report.mjs" "$test_dir" "${test_dir}/relatorio.md"

grep -Fq '| leitura-smoke | 120 | 4.0 | 620.0 ms | 800.0 ms | 0.00% | 100.00% | FALHOU |' "${test_dir}/relatorio.md"
grep -Fq '| leitura-smoke | backend | 60.0% | 95.0% | 278.0 MiB | 300.0 MiB | 14.7% |' "${test_dir}/relatorio.md"
grep -Fq 'latência p95 de 620.0 ms' "${test_dir}/relatorio.md"
grep -Fq 'pico de CPU de 95.0%' "${test_dir}/relatorio.md"

echo "Relatório k6 consolidado validado."
