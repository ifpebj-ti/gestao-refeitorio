#!/usr/bin/env bash
set -Eeuo pipefail

apply=false
[[ "${1:-}" == "--apply" ]] && { apply=true; shift; }
readonly allowlist="${1:?informe o TSV revisado}"
readonly overlay="${2:-docker-compose.prod.yml}"
compose=(docker compose -f docker-compose.yml -f "$overlay")

if [[ "$apply" != true ]]; then
  echo "DRY-RUN: nenhuma alteração será executada."
  exec "$(dirname "$0")/security-test-data-inventory.sh" "$allowlist" "$overlay"
fi

: "${APPROVED_INVENTORY_SHA256:?informe o hash aprovado do inventário}"
: "${BACKUP_FILE:?informe o backup verificável}"
: "${BACKUP_SHA256:?informe o SHA-256 do backup}"
[[ -s "$BACKUP_FILE" ]] || { echo "Backup ausente ou vazio." >&2; exit 1; }
[[ "$(sha256sum "$allowlist" | awk '{print $1}')" == "$APPROVED_INVENTORY_SHA256" ]] || { echo "Inventário difere do aprovado." >&2; exit 1; }
[[ "$(sha256sum "$BACKUP_FILE" | awk '{print $1}')" == "$BACKUP_SHA256" ]] || { echo "Checksum do backup inválido." >&2; exit 1; }

values=""
while IFS=$'\t' read -r entity id _reason; do
  [[ -z "$entity" || "$entity" == \#* ]] && continue
  [[ "$entity" =~ ^(usuarios|produtos|remetentes|cardapios)$ ]] || { echo "Entidade inválida." >&2; exit 1; }
  [[ "$id" =~ ^[0-9a-fA-F-]{36}$ ]] || { echo "UUID inválido." >&2; exit 1; }
  values+="${values:+,}('$entity','$id'::uuid)"
done < "$allowlist"
[[ -n "$values" ]] || { echo "Inventário vazio." >&2; exit 1; }

"${compose[@]}" exec -T db sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<SQL
BEGIN;
CREATE TEMP TABLE cleanup_alvos(entidade text, id uuid, PRIMARY KEY(entidade,id));
INSERT INTO cleanup_alvos VALUES $values;

DO \$\$
BEGIN
  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a JOIN movimentacoes m ON a.entidade='produtos' AND m.produto_id=a.id
  ) THEN RAISE EXCEPTION 'Produto possui movimentação legítima/dependente; higienização cancelada'; END IF;
END \$\$;

DELETE FROM itens_cardapio WHERE cardapio_id IN (SELECT id FROM cleanup_alvos WHERE entidade='cardapios');
DELETE FROM cardapios WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='cardapios');
DELETE FROM itens_cardapio WHERE produto_id IN (SELECT id FROM cleanup_alvos WHERE entidade='produtos');
DELETE FROM produtos WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='produtos');

UPDATE remetentes SET nome='Remetente removido ' || left(id::text,8), documento=NULL, contato=NULL, ativo=false
 WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='remetentes');
UPDATE usuarios SET nome='Conta de teste removida', email='removido+' || id || '@invalid.local',
       senha_hash=NULL, ativo=false, versao_sessao=versao_sessao+1
 WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='usuarios');

COMMIT;
SQL

echo "Higienização transacional concluída a partir do inventário aprovado; backup preservado em $BACKUP_FILE."
