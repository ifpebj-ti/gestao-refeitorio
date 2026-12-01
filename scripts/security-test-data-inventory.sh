#!/usr/bin/env bash
set -Eeuo pipefail

readonly allowlist="${1:?informe o TSV aprovado (entidade<TAB>uuid<TAB>motivo)}"
readonly overlay="${2:-docker-compose.prod.yml}"
compose=(docker compose -f docker-compose.yml -f "$overlay")
values=""

while IFS=$'\t' read -r entity id _reason; do
  [[ -z "$entity" || "$entity" == \#* ]] && continue
  [[ "$entity" =~ ^(usuarios|produtos|remetentes|cardapios)$ ]] || { echo "Entidade inválida: $entity" >&2; exit 1; }
  [[ "$id" =~ ^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$ ]] || { echo "UUID inválido" >&2; exit 1; }
  values+="${values:+,}('$entity','$id'::uuid)"
done < "$allowlist"

[[ -n "$values" ]] || { echo "Inventário vazio; nenhuma ação permitida." >&2; exit 1; }

"${compose[@]}" exec -T db sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<SQL
WITH alvo(entidade,id) AS (VALUES $values)
SELECT entidade, id,
  CASE entidade
    WHEN 'usuarios' THEN (SELECT count(*) FROM movimentacoes WHERE responsavel_id=alvo.id)
      + (SELECT count(*) FROM notas WHERE registrado_por_id=alvo.id OR validado_por_id=alvo.id)
    WHEN 'produtos' THEN (SELECT count(*) FROM movimentacoes WHERE produto_id=alvo.id)
      + (SELECT count(*) FROM itens_cardapio WHERE produto_id=alvo.id)
    WHEN 'remetentes' THEN (SELECT count(*) FROM notas WHERE remetente_id=alvo.id)
    WHEN 'cardapios' THEN (SELECT count(*) FROM itens_cardapio WHERE cardapio_id=alvo.id)
  END AS dependencias,
  CASE entidade
    WHEN 'usuarios' THEN EXISTS(SELECT 1 FROM usuarios WHERE usuarios.id=alvo.id)
    WHEN 'produtos' THEN EXISTS(SELECT 1 FROM produtos WHERE produtos.id=alvo.id)
    WHEN 'remetentes' THEN EXISTS(SELECT 1 FROM remetentes WHERE remetentes.id=alvo.id)
    WHEN 'cardapios' THEN EXISTS(SELECT 1 FROM cardapios WHERE cardapios.id=alvo.id)
  END AS existe
FROM alvo ORDER BY entidade,id;
SQL

sha256sum "$allowlist"
echo "Inventário somente leitura concluído; revise e aprove este SHA-256 antes da higienização."
