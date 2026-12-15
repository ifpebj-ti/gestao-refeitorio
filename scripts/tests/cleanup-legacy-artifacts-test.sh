#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly cleanup_script="${project_dir}/scripts/cleanup-legacy-artifacts.sh"
readonly test_dir="$(mktemp -d)"
readonly fake_bin="${test_dir}/bin"
readonly fixture_dir="${test_dir}/fixtures"

cleanup() { rm -rf -- "$test_dir"; }
trap cleanup EXIT
mkdir -p "$fake_bin" "$fixture_dir"

fail() { echo "FALHA: $*" >&2; exit 1; }

cat >"${fake_bin}/gh" <<'MOCK'
#!/usr/bin/env bash
set -Eeuo pipefail
printf '%s\n' "$*" >>"$MOCK_GH_LOG"
if [[ "$*" == *"--method DELETE"* ]]; then
  exit 0
fi
if [[ "$*" == *"gestao-refeitorio-backend/versions"* ]]; then
  cat "$FIXTURE_DIR/backend.json"
else
  cat "$FIXTURE_DIR/frontend.json"
fi
MOCK

cat >"${fake_bin}/git" <<'MOCK'
#!/usr/bin/env bash
set -Eeuo pipefail
printf '%s\n' "$*" >>"$MOCK_GIT_LOG"
if [[ "$1" == "ls-remote" ]]; then
  printf '%s\trefs/tags/0.0.1\n' 'b14b17d3f8e45e70c4ca6d17d04ff8ae68e18b1f'
fi
MOCK
chmod +x "${fake_bin}/gh" "${fake_bin}/git"

cat >"${fixture_dir}/backend.json" <<'JSON'
[
  {"id":101,"created_at":"2026-08-01T00:00:00Z","metadata":{"container":{"tags":["dev","dev-abc","sha-abc"]}}},
  {"id":102,"created_at":"2026-08-02T00:00:00Z","metadata":{"container":{"tags":["0.0.1"]}}},
  {"id":103,"created_at":"2026-12-09T00:00:00Z","metadata":{"container":{"tags":["0.26.0","gestao-refeitorio-v0.26.0","latest"]}}}
]
JSON
cp "${fixture_dir}/backend.json" "${fixture_dir}/frontend.json"

export PATH="${fake_bin}:${PATH}"
export FIXTURE_DIR="$fixture_dir"
export MOCK_GH_LOG="${test_dir}/gh.log"
export MOCK_GIT_LOG="${test_dir}/git.log"
export LEGACY_CLEANUP_REPORT="${test_dir}/report.md"

bash "$cleanup_script" --audit >/dev/null
[[ "$(grep -c -- '--method DELETE' "$MOCK_GH_LOG" || true)" -eq 0 ]] ||
  fail "auditoria não pode excluir versões"
grep -Fq 'Auditoria concluída sem alterações remotas.' "$LEGACY_CLEANUP_REPORT" ||
  fail "resultado da auditoria não foi documentado"

: >"$MOCK_GH_LOG"
: >"$MOCK_GIT_LOG"
bash "$cleanup_script" --apply >/dev/null
[[ "$(grep -c -- '--method DELETE' "$MOCK_GH_LOG")" -eq 4 ]] ||
  fail "apply deveria excluir duas versões de cada pacote"
grep -Fq 'push origin :refs/tags/0.0.1' "$MOCK_GIT_LOG" ||
  fail "tag Git legada não foi removida"

cat >"${fixture_dir}/backend.json" <<'JSON'
[
  {"id":999,"created_at":"2026-08-01T00:00:00Z","metadata":{"container":{"tags":["dev-perigosa","0.26.0"]}}}
]
JSON
cp "${fixture_dir}/backend.json" "${fixture_dir}/frontend.json"
: >"$MOCK_GH_LOG"
: >"$MOCK_GIT_LOG"
bash "$cleanup_script" --apply >/dev/null
[[ "$(grep -c -- '--method DELETE' "$MOCK_GH_LOG" || true)" -eq 0 ]] ||
  fail "versão com alias protegido foi excluída"
grep -Fq 'push origin :refs/tags/0.0.1' "$MOCK_GIT_LOG" ||
  fail "a preservação da versão mista não deveria bloquear a tag Git legada"
grep -Fq 'Foram preservadas 2 versões com aliases protegidos.' "$LEGACY_CLEANUP_REPORT" ||
  fail "versão mista preservada não foi documentada"

echo "OK: limpeza audita, remove somente legados e preserva releases compartilhadas"
