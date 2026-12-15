#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly validator="${project_dir}/scripts/validate-trivy-ignore.mjs"
readonly fixture="$(mktemp)"
cleanup() { rm -f -- "$fixture"; }
trap cleanup EXIT

TRIVY_IGNORE_TODAY=2026-12-15 node "$validator" "${project_dir}/.trivyignore.yaml" >/dev/null

cat >"$fixture" <<'YAML'
vulnerabilities:
  - id: CVE-2026-12345
    statement: >-
      Exceção temporária para teste.
    responsible: equipe-devsecops
    expired_at: 2026-12-31
YAML
TRIVY_IGNORE_TODAY=2026-12-15 node "$validator" "$fixture" >/dev/null

sed 's/2026-12-31/2026-12-14/' "$fixture" >"${fixture}.expired"
if TRIVY_IGNORE_TODAY=2026-12-15 node "$validator" "${fixture}.expired" >/dev/null 2>&1; then
  echo "FALHA: exceção expirada foi aceita" >&2
  exit 1
fi
rm -f -- "${fixture}.expired"

sed '/responsible:/d' "$fixture" >"${fixture}.ownerless"
if TRIVY_IGNORE_TODAY=2026-12-15 node "$validator" "${fixture}.ownerless" >/dev/null 2>&1; then
  echo "FALHA: exceção sem responsável foi aceita" >&2
  exit 1
fi
rm -f -- "${fixture}.ownerless"

echo "OK: política de exceções do Trivy validada"
