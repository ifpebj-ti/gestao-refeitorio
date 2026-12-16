#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly fixture="$(mktemp)"
readonly report="$(mktemp)"
cleanup() { rm -f -- "$fixture" "$report"; }
trap cleanup EXIT

cat >"$fixture" <<'JSON'
[
  {"state":"open","rule":{"category":"maintainability","severity":"note"}},
  {"state":"open","rule":{"category":"maintainability","severity":"warning"}},
  {"state":"dismissed","rule":{"category":"reliability","severity":"error"}}
]
JSON

node "${project_dir}/scripts/code-quality-report.mjs" \
  --repository ifpebj-ti/gestao-refeitorio \
  --input "$fixture" \
  --commit abc123 \
  --generated-at 2026-12-15T00:00:00Z >"$report"

grep -Fq '| Maintainability | **Fair** | 0 | 1 | 1 |' "$report"
grep -Fq '| Reliability | **Excellent** | 0 | 0 | 0 |' "$report"
grep -Fq -- '- Achados abertos retornados: `2`' "$report"
! grep -Fq 'GH_TOKEN' "$report"

echo "OK: notas de qualidade derivadas por categoria e severidade"
