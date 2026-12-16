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
: "${APPROVAL_REFERENCE:?informe a referência pública/interna da aprovação}"
: "${BACKUP_FILE:?informe o backup verificável}"
: "${BACKUP_SHA256:?informe o SHA-256 do backup}"
: "${EVIDENCE_FILE:?informe o arquivo que receberá as evidências sem PII}"
[[ "$APPROVED_INVENTORY_SHA256" =~ ^[a-fA-F0-9]{64}$ ]] || { echo "Hash do inventário inválido." >&2; exit 1; }
[[ "$BACKUP_SHA256" =~ ^[a-fA-F0-9]{64}$ ]] || { echo "Hash do backup inválido." >&2; exit 1; }
[[ "$APPROVAL_REFERENCE" =~ ^[A-Za-z0-9._:/#-]{3,200}$ ]] || { echo "Referência de aprovação inválida." >&2; exit 1; }
[[ -s "$BACKUP_FILE" ]] || { echo "Backup ausente ou vazio." >&2; exit 1; }
[[ -d "$(dirname "$EVIDENCE_FILE")" ]] || { echo "Diretório de evidências inexistente." >&2; exit 1; }
[[ ! -e "$EVIDENCE_FILE" && ! -L "$EVIDENCE_FILE" ]] || { echo "Arquivo de evidências já existe." >&2; exit 1; }
[[ "$(sha256sum "$allowlist" | awk '{print $1}')" == "${APPROVED_INVENTORY_SHA256,,}" ]] || {
  echo "Inventário difere do aprovado." >&2; exit 1;
}
[[ "$(sha256sum "$BACKUP_FILE" | awk '{print $1}')" == "${BACKUP_SHA256,,}" ]] || {
  echo "Checksum do backup inválido." >&2; exit 1;
}
gzip -t "$BACKUP_FILE" || { echo "Backup gzip corrompido." >&2; exit 1; }
gzip -dc "$BACKUP_FILE" | tail -n 10 | grep -Fq 'PostgreSQL database dump complete' || {
  echo "Backup não contém a marca de conclusão do pg_dump." >&2; exit 1;
}

values=""
declare -A seen=()
line=0
while IFS=$'\t' read -r entity id reason extra || [[ -n "${entity}${id}${reason}${extra}" ]]; do
  ((line += 1))
  entity="${entity%$'\r'}"
  id="${id%$'\r'}"
  reason="${reason%$'\r'}"
  extra="${extra%$'\r'}"
  [[ -z "$entity" || "$entity" == \#* ]] && continue
  [[ "$entity" =~ ^(usuarios|produtos|remetentes|cardapios|itens_cardapio|notas|movimentacoes)$ ]] || {
    echo "Entidade inválida na linha $line." >&2; exit 1;
  }
  [[ "$id" =~ ^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$ ]] || {
    echo "UUID inválido na linha $line." >&2; exit 1;
  }
  [[ -n "$reason" && -z "$extra" ]] || { echo "TSV inválido na linha $line." >&2; exit 1; }
  key="${entity}:${id,,}"
  [[ -z "${seen[$key]:-}" ]] || { echo "Registro duplicado na linha $line." >&2; exit 1; }
  seen[$key]=1
  values+="${values:+,}('$entity','$id'::uuid)"
done < "$allowlist"
[[ -n "$values" ]] || { echo "Inventário vazio." >&2; exit 1; }

umask 077
touch "$EVIDENCE_FILE"
exec > >(tee "$EVIDENCE_FILE") 2>&1
trap 'status=$?; printf "resultado=falha status=%s\n" "$status"; exit "$status"' ERR
printf 'inicio=%s\ninventario_sha256=%s\nbackup_sha256=%s\naprovacao=%s\n' \
  "$(date -u '+%Y-%m-%dT%H:%M:%SZ')" "${APPROVED_INVENTORY_SHA256,,}" "${BACKUP_SHA256,,}" "$APPROVAL_REFERENCE"

"${compose[@]}" exec -T db sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<SQL
BEGIN;
SELECT pg_advisory_xact_lock(hashtext('security-test-data-cleanup'));
LOCK TABLE usuarios, produtos, remetentes, cardapios, itens_cardapio, notas, nota_documentos,
  nota_movimentacoes, movimentacoes, movimentacao_fotos, producoes_internas, cardapio_semanal,
  auditoria IN SHARE ROW EXCLUSIVE MODE;

CREATE TEMP TABLE cleanup_alvos(entidade text, id uuid, PRIMARY KEY(entidade,id));
INSERT INTO cleanup_alvos VALUES $values;

DO \$\$
BEGIN
  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a
    JOIN nota_movimentacoes nm ON a.entidade='notas' AND nm.nota_id=a.id
    WHERE NOT EXISTS (SELECT 1 FROM cleanup_alvos m WHERE m.entidade='movimentacoes' AND m.id=nm.movimentacao_id)
  ) THEN RAISE EXCEPTION 'Nota artificial está ligada a movimentação não aprovada'; END IF;

  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a
    JOIN nota_movimentacoes nm ON a.entidade='movimentacoes' AND nm.movimentacao_id=a.id
    WHERE NOT EXISTS (SELECT 1 FROM cleanup_alvos n WHERE n.entidade='notas' AND n.id=nm.nota_id)
  ) THEN RAISE EXCEPTION 'Movimentação artificial está ligada a nota não aprovada'; END IF;

  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a JOIN movimentacoes m ON a.entidade='produtos' AND m.produto_id=a.id
    WHERE NOT EXISTS (SELECT 1 FROM cleanup_alvos x WHERE x.entidade='movimentacoes' AND x.id=m.id)
  ) THEN RAISE EXCEPTION 'Produto artificial possui movimentação não aprovada'; END IF;

  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a JOIN itens_cardapio i ON a.entidade='produtos' AND i.produto_id=a.id
    WHERE NOT EXISTS (SELECT 1 FROM cleanup_alvos x WHERE x.entidade='itens_cardapio' AND x.id=i.id)
      AND NOT EXISTS (SELECT 1 FROM cleanup_alvos c WHERE c.entidade='cardapios' AND c.id=i.cardapio_id)
  ) THEN RAISE EXCEPTION 'Produto artificial está em item/cardápio não aprovado'; END IF;

  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a JOIN notas n ON a.entidade='remetentes' AND n.remetente_id=a.id
    WHERE NOT EXISTS (SELECT 1 FROM cleanup_alvos x WHERE x.entidade='notas' AND x.id=n.id)
  ) THEN RAISE EXCEPTION 'Remetente artificial possui nota não aprovada'; END IF;

  IF NOT EXISTS (
    SELECT 1 FROM usuarios u
    WHERE u.ativo AND u.perfil='ADMIN'
      AND NOT EXISTS (SELECT 1 FROM cleanup_alvos a WHERE a.entidade='usuarios' AND a.id=u.id)
  ) THEN RAISE EXCEPTION 'Higienização deixaria o sistema sem administrador ativo'; END IF;
END \$\$;

CREATE TEMP TABLE cleanup_produtos_afetados AS
SELECT DISTINCT m.produto_id
FROM movimentacoes m JOIN cleanup_alvos a ON a.entidade='movimentacoes' AND a.id=m.id;

DELETE FROM nota_documentos WHERE nota_id IN (SELECT id FROM cleanup_alvos WHERE entidade='notas');
DELETE FROM nota_movimentacoes
 WHERE nota_id IN (SELECT id FROM cleanup_alvos WHERE entidade='notas')
    OR movimentacao_id IN (SELECT id FROM cleanup_alvos WHERE entidade='movimentacoes');
DELETE FROM notas WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='notas');
DELETE FROM movimentacao_fotos WHERE movimentacao_id IN (SELECT id FROM cleanup_alvos WHERE entidade='movimentacoes');
DELETE FROM producoes_internas WHERE movimentacao_id IN (SELECT id FROM cleanup_alvos WHERE entidade='movimentacoes');
DELETE FROM movimentacoes WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='movimentacoes');

UPDATE produtos p
SET saldo_atual = COALESCE((
  SELECT sum(CASE WHEN m.tipo='ENTRADA' THEN m.quantidade ELSE -m.quantidade END)
  FROM movimentacoes m WHERE m.produto_id=p.id
), 0)
WHERE p.id IN (SELECT produto_id FROM cleanup_produtos_afetados);

DELETE FROM itens_cardapio
 WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='itens_cardapio')
    OR cardapio_id IN (SELECT id FROM cleanup_alvos WHERE entidade='cardapios');
DELETE FROM cardapios WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='cardapios');
DELETE FROM produtos WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='produtos');
DELETE FROM remetentes WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='remetentes');

UPDATE usuarios
SET nome='Conta de teste removida', email='removido+' || id || '@invalid.local',
    senha_hash=NULL, ativo=false, versao_sessao=versao_sessao+1,
    anonimizado_em=COALESCE(anonimizado_em, now())
WHERE id IN (SELECT id FROM cleanup_alvos WHERE entidade='usuarios')
  AND (ativo OR senha_hash IS NOT NULL OR anonimizado_em IS NULL
       OR email <> 'removido+' || id || '@invalid.local');

DO \$\$
BEGIN
  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a
    WHERE (a.entidade='produtos' AND EXISTS(SELECT 1 FROM produtos x WHERE x.id=a.id))
       OR (a.entidade='remetentes' AND EXISTS(SELECT 1 FROM remetentes x WHERE x.id=a.id))
       OR (a.entidade='cardapios' AND EXISTS(SELECT 1 FROM cardapios x WHERE x.id=a.id))
       OR (a.entidade='itens_cardapio' AND EXISTS(SELECT 1 FROM itens_cardapio x WHERE x.id=a.id))
       OR (a.entidade='notas' AND EXISTS(SELECT 1 FROM notas x WHERE x.id=a.id))
       OR (a.entidade='movimentacoes' AND EXISTS(SELECT 1 FROM movimentacoes x WHERE x.id=a.id))
  ) THEN RAISE EXCEPTION 'Validação falhou: há registros artificiais remanescentes'; END IF;

  IF EXISTS (
    SELECT 1 FROM cleanup_alvos a JOIN usuarios u ON a.entidade='usuarios' AND u.id=a.id
    WHERE u.ativo OR u.anonimizado_em IS NULL OR u.senha_hash IS NOT NULL
  ) THEN RAISE EXCEPTION 'Validação falhou: há contas não anonimizadas'; END IF;
END \$\$;

SET CONSTRAINTS ALL IMMEDIATE;

SELECT entidade, count(*) AS alvos_aprovados
FROM cleanup_alvos GROUP BY entidade ORDER BY entidade;
SELECT 'alvos_fisicos_remanescentes' AS verificacao, count(*) AS total
FROM cleanup_alvos a
WHERE (a.entidade='produtos' AND EXISTS(SELECT 1 FROM produtos x WHERE x.id=a.id))
   OR (a.entidade='remetentes' AND EXISTS(SELECT 1 FROM remetentes x WHERE x.id=a.id))
   OR (a.entidade='cardapios' AND EXISTS(SELECT 1 FROM cardapios x WHERE x.id=a.id))
   OR (a.entidade='itens_cardapio' AND EXISTS(SELECT 1 FROM itens_cardapio x WHERE x.id=a.id))
   OR (a.entidade='notas' AND EXISTS(SELECT 1 FROM notas x WHERE x.id=a.id))
   OR (a.entidade='movimentacoes' AND EXISTS(SELECT 1 FROM movimentacoes x WHERE x.id=a.id));
SELECT 'contas_nao_anonimizadas' AS verificacao, count(*) AS total
FROM cleanup_alvos a JOIN usuarios u ON a.entidade='usuarios' AND u.id=a.id
WHERE u.ativo OR u.anonimizado_em IS NULL OR u.senha_hash IS NOT NULL;

COMMIT;
SQL

trap - ERR
printf 'fim=%s\nresultado=sucesso\n' "$(date -u '+%Y-%m-%dT%H:%M:%SZ')"
echo "Higienização transacional concluída; evidências gravadas sem PII."
