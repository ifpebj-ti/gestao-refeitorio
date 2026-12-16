#!/usr/bin/env bash
set -Eeuo pipefail

readonly allowlist="${1:?informe o TSV revisável (entidade<TAB>uuid<TAB>motivo)}"
readonly overlay="${2:-docker-compose.prod.yml}"
compose=(docker compose -f docker-compose.yml -f "$overlay")
values=""
declare -A seen=()

[[ -f "$allowlist" ]] || { echo "Inventário não encontrado: $allowlist" >&2; exit 1; }

line=0
while IFS=$'\t' read -r entity id reason extra || [[ -n "${entity}${id}${reason}${extra}" ]]; do
  ((line += 1))
  entity="${entity%$'\r'}"
  id="${id%$'\r'}"
  reason="${reason%$'\r'}"
  extra="${extra%$'\r'}"
  [[ -z "$entity" || "$entity" == \#* ]] && continue
  [[ "$entity" =~ ^(usuarios|produtos|remetentes|cardapios|itens_cardapio|notas|movimentacoes)$ ]] || {
    echo "Entidade inválida na linha $line: $entity" >&2; exit 1;
  }
  [[ "$id" =~ ^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$ ]] || {
    echo "UUID inválido na linha $line." >&2; exit 1;
  }
  [[ -n "$reason" && -z "$extra" ]] || {
    echo "A linha $line deve ter exatamente três colunas e uma justificativa." >&2; exit 1;
  }
  key="${entity}:${id,,}"
  [[ -z "${seen[$key]:-}" ]] || { echo "Registro duplicado na linha $line." >&2; exit 1; }
  seen[$key]=1
  values+="${values:+,}('$entity','$id'::uuid)"
done < "$allowlist"

[[ -n "$values" ]] || { echo "Inventário vazio; nenhuma ação permitida." >&2; exit 1; }

"${compose[@]}" exec -T db sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<SQL
WITH alvo(entidade,id) AS (VALUES $values)
SELECT entidade, id,
  CASE entidade
    WHEN 'usuarios' THEN (SELECT count(*) FROM movimentacoes WHERE responsavel_id=alvo.id)
      + (SELECT count(*) FROM notas WHERE registrado_por_id=alvo.id OR validado_por_id=alvo.id)
      + (SELECT count(*) FROM cardapio_semanal WHERE atualizado_por=alvo.id)
      + (SELECT count(*) FROM auditoria WHERE ator_id=alvo.id)
    WHEN 'produtos' THEN (SELECT count(*) FROM movimentacoes WHERE produto_id=alvo.id)
      + (SELECT count(*) FROM itens_cardapio WHERE produto_id=alvo.id)
    WHEN 'remetentes' THEN (SELECT count(*) FROM notas WHERE remetente_id=alvo.id)
    WHEN 'cardapios' THEN (SELECT count(*) FROM itens_cardapio WHERE cardapio_id=alvo.id)
    WHEN 'notas' THEN (SELECT count(*) FROM nota_movimentacoes WHERE nota_id=alvo.id)
      + (SELECT count(*) FROM nota_documentos WHERE nota_id=alvo.id)
    WHEN 'movimentacoes' THEN (SELECT count(*) FROM nota_movimentacoes WHERE movimentacao_id=alvo.id)
      + (SELECT count(*) FROM movimentacao_fotos WHERE movimentacao_id=alvo.id)
      + (SELECT count(*) FROM producoes_internas WHERE movimentacao_id=alvo.id)
    WHEN 'itens_cardapio' THEN 0
  END AS dependencias,
  CASE entidade
    WHEN 'usuarios' THEN EXISTS(SELECT 1 FROM usuarios WHERE usuarios.id=alvo.id)
    WHEN 'produtos' THEN EXISTS(SELECT 1 FROM produtos WHERE produtos.id=alvo.id)
    WHEN 'remetentes' THEN EXISTS(SELECT 1 FROM remetentes WHERE remetentes.id=alvo.id)
    WHEN 'cardapios' THEN EXISTS(SELECT 1 FROM cardapios WHERE cardapios.id=alvo.id)
    WHEN 'itens_cardapio' THEN EXISTS(SELECT 1 FROM itens_cardapio WHERE itens_cardapio.id=alvo.id)
    WHEN 'notas' THEN EXISTS(SELECT 1 FROM notas WHERE notas.id=alvo.id)
    WHEN 'movimentacoes' THEN EXISTS(SELECT 1 FROM movimentacoes WHERE movimentacoes.id=alvo.id)
  END AS existe
FROM alvo ORDER BY entidade,id;
SQL

sha256sum "$allowlist"
echo "Inventário somente leitura concluído; revise e aprove este SHA-256 antes da higienização."
