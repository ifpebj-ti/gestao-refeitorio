#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly inventory_script="${project_dir}/scripts/security-test-data-inventory.sh"
readonly cleanup_script="${project_dir}/scripts/cleanup-security-test-data.sh"
readonly test_dir="$(mktemp -d)"
readonly fake_bin="${test_dir}/bin"
readonly allowlist="${test_dir}/inventario.tsv"
readonly backup="${test_dir}/backup.sql.gz"
readonly evidence="${test_dir}/evidencia.txt"
readonly sql_capture="${test_dir}/captured.sql"

cleanup() { rm -rf -- "$test_dir"; }
trap cleanup EXIT
mkdir -p "$fake_bin"

fail() { echo "FALHA: $*" >&2; exit 1; }
assert_contains() { grep -Fq -- "$2" "$1" || fail "$1 não contém: $2"; }

cat >"${fake_bin}/docker" <<'MOCK'
#!/usr/bin/env bash
set -Eeuo pipefail
cat >"$MOCK_SQL_CAPTURE"
printf 'execução psql simulada\n'
MOCK
chmod +x "${fake_bin}/docker"

cat >"$allowlist" <<'TSV'
# entidade	uuid	motivo/referência da evidência (sem PII)
usuarios	00000000-0000-0000-0000-000000000001	issue-440-usuario
produtos	00000000-0000-0000-0000-000000000002	issue-440-produto
remetentes	00000000-0000-0000-0000-000000000003	issue-440-remetente
cardapios	00000000-0000-0000-0000-000000000004	issue-440-cardapio
itens_cardapio	00000000-0000-0000-0000-000000000005	issue-440-item
notas	00000000-0000-0000-0000-000000000006	issue-440-nota
movimentacoes	00000000-0000-0000-0000-000000000007	issue-440-movimentacao
TSV

PATH="${fake_bin}:${PATH}" MOCK_SQL_CAPTURE="$sql_capture" \
  bash "$cleanup_script" "$allowlist" >/dev/null
assert_contains "$sql_capture" "WITH alvo(entidade,id) AS"
assert_contains "$sql_capture" "WHEN 'notas'"
assert_contains "$sql_capture" "WHEN 'movimentacoes'"
if grep -Eq '^[[:space:]]*(DELETE|UPDATE|BEGIN;)' "$sql_capture"; then
  fail "dry-run enviou SQL mutável"
fi

cp "$allowlist" "${test_dir}/duplicado.tsv"
printf 'usuarios\t00000000-0000-0000-0000-000000000001\tduplicado\n' >>"${test_dir}/duplicado.tsv"
if PATH="${fake_bin}:${PATH}" MOCK_SQL_CAPTURE="$sql_capture" \
  bash "$inventory_script" "${test_dir}/duplicado.tsv" >/dev/null 2>&1; then
  fail "inventário duplicado deveria ser recusado"
fi

printf '%s\n' '-- PostgreSQL database dump complete' | gzip -9 >"$backup"
inventory_hash="$(sha256sum "$allowlist" | awk '{print $1}')"
backup_hash="$(sha256sum "$backup" | awk '{print $1}')"

if PATH="${fake_bin}:${PATH}" MOCK_SQL_CAPTURE="$sql_capture" \
  APPROVED_INVENTORY_SHA256="$inventory_hash" BACKUP_FILE="$backup" BACKUP_SHA256="$backup_hash" \
  EVIDENCE_FILE="$evidence" bash "$cleanup_script" --apply "$allowlist" >/dev/null 2>&1; then
  fail "apply sem referência de aprovação deveria ser recusado"
fi

printf 'não é um dump' >"${test_dir}/invalido.gz"
invalid_hash="$(sha256sum "${test_dir}/invalido.gz" | awk '{print $1}')"
if PATH="${fake_bin}:${PATH}" MOCK_SQL_CAPTURE="$sql_capture" \
  APPROVED_INVENTORY_SHA256="$inventory_hash" APPROVAL_REFERENCE='issue-440#aprovado' \
  BACKUP_FILE="${test_dir}/invalido.gz" BACKUP_SHA256="$invalid_hash" EVIDENCE_FILE="$evidence" \
  bash "$cleanup_script" --apply "$allowlist" >/dev/null 2>&1; then
  fail "arquivo arbitrário não pode ser aceito como backup"
fi

: >"$sql_capture"
PATH="${fake_bin}:${PATH}" MOCK_SQL_CAPTURE="$sql_capture" \
  APPROVED_INVENTORY_SHA256="$inventory_hash" APPROVAL_REFERENCE='issue-440#aprovado' \
  BACKUP_FILE="$backup" BACKUP_SHA256="$backup_hash" EVIDENCE_FILE="$evidence" \
  bash "$cleanup_script" --apply "$allowlist" >/dev/null

for expected in \
  'BEGIN;' \
  "pg_advisory_xact_lock" \
  "Nota artificial está ligada a movimentação não aprovada" \
  "Produto artificial possui movimentação não aprovada" \
  "Remetente artificial possui nota não aprovada" \
  'DELETE FROM nota_documentos' \
  'DELETE FROM nota_movimentacoes' \
  'DELETE FROM movimentacao_fotos' \
  'DELETE FROM producoes_internas' \
  'DELETE FROM movimentacoes' \
  'DELETE FROM itens_cardapio' \
  'DELETE FROM cardapios' \
  'DELETE FROM produtos' \
  'DELETE FROM remetentes' \
  'anonimizado_em=COALESCE' \
  'Validação falhou: há registros artificiais remanescentes' \
  'Validação falhou: há contas não anonimizadas' \
  'SET CONSTRAINTS ALL IMMEDIATE' \
  'alvos_fisicos_remanescentes' \
  'COMMIT;'; do
  assert_contains "$sql_capture" "$expected"
done

assert_contains "$evidence" "inventario_sha256=$inventory_hash"
assert_contains "$evidence" 'aprovacao=issue-440#aprovado'
assert_contains "$evidence" 'resultado=sucesso'
if grep -Fq 'issue-440-usuario' "$evidence"; then
  fail "evidência expôs justificativa do inventário"
fi

if PATH="${fake_bin}:${PATH}" MOCK_SQL_CAPTURE="$sql_capture" \
  APPROVED_INVENTORY_SHA256="$inventory_hash" APPROVAL_REFERENCE='issue-440#aprovado' \
  BACKUP_FILE="$backup" BACKUP_SHA256="$backup_hash" EVIDENCE_FILE="$evidence" \
  bash "$cleanup_script" --apply "$allowlist" >/dev/null 2>&1; then
  fail "arquivo de evidência existente não pode ser sobrescrito"
fi

echo "OK: higienização exige aprovação e backup, protege vínculos e gera evidência sem PII"
