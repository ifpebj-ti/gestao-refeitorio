#!/usr/bin/env bash
set -Eeuo pipefail

readonly mode="${1:---audit}"
readonly owner="${GITHUB_REPOSITORY_OWNER:-ifpebj-ti}"
readonly repository="${GITHUB_REPOSITORY:-ifpebj-ti/gestao-refeitorio}"
readonly script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly legacy_git_tag="0.0.1"
readonly legacy_git_tag_sha="b14b17d3f8e45e70c4ca6d17d04ff8ae68e18b1f"
readonly report_file="${LEGACY_CLEANUP_REPORT:-legacy-artifacts-report.md}"
readonly -a packages=(gestao-refeitorio-backend gestao-refeitorio-frontend)

fail() { echo "FALHA: $*" >&2; exit 1; }
[[ "$mode" == "--audit" || "$mode" == "--apply" ]] || fail "use --audit ou --apply"

for command_name in gh git mktemp node; do
  command -v "$command_name" >/dev/null 2>&1 || fail "comando obrigatório ausente: ${command_name}"
done

readonly work_dir="$(mktemp -d)"
readonly candidates_file="${work_dir}/candidates.tsv"
cleanup() { rm -rf -- "$work_dir"; }
trap cleanup EXIT
: >"$candidates_file"

cat >"$report_file" <<EOF
# Limpeza de artefatos legados

- Execução UTC: $(date -u '+%Y-%m-%dT%H:%M:%SZ')
- Repositório: \`${repository}\`
- Modo: \`${mode#--}\`
- Tags protegidas: releases semânticas, \`latest\` e tags do Release Please

## Versões GHCR identificadas

EOF

for package in "${packages[@]}"; do
  pages_file="${work_dir}/${package}-pages.json"
  gh api --paginate --slurp \
    -H "X-GitHub-Api-Version: 2022-11-28" \
    "/orgs/${owner}/packages/container/${package}/versions?per_page=100" >"$pages_file"
  node "${script_dir}/identify-legacy-package-versions.mjs" \
    "$package" "$pages_file" >>"$candidates_file"
done

if [[ ! -s "$candidates_file" ]]; then
  echo "Nenhuma versão GHCR legada foi encontrada." | tee -a "$report_file"
else
  while IFS=$'\t' read -r package version_id created_at tags protected_tags; do
    printf -- '- `%s` versão `%s` (%s): `%s`\n' \
      "$package" "$version_id" "$created_at" "$tags" | tee -a "$report_file"
  done <"$candidates_file"
fi

preserved_count=0
while IFS=$'\t' read -r package version_id created_at tags protected_tags; do
  if [[ -n "$protected_tags" ]]; then
    preserved_count=$((preserved_count + 1))
  fi
done <"$candidates_file"
if (( preserved_count > 0 )); then
  {
    echo
    echo "## Versões preservadas"
    echo
    echo "Estas versões não serão excluídas porque também possuem tags protegidas:"
    while IFS=$'\t' read -r package version_id created_at tags protected_tags; do
      [[ -z "$protected_tags" ]] || printf -- '- `%s`/`%s`: `%s`\n' "$package" "$version_id" "$protected_tags"
    done <"$candidates_file"
  } | tee -a "$report_file"
fi

remote_tag_sha="$(git ls-remote --tags --refs origin "refs/tags/${legacy_git_tag}" | awk '{print $1}')"
if [[ -n "$remote_tag_sha" && "$remote_tag_sha" != "$legacy_git_tag_sha" ]]; then
  fail "a tag ${legacy_git_tag} aponta para ${remote_tag_sha}, diferente do SHA histórico esperado"
fi

{
  echo
  echo "## Tag Git legada"
  echo
  if [[ -n "$remote_tag_sha" ]]; then
    echo "- \`${legacy_git_tag}\` aponta para \`${remote_tag_sha}\` e é candidata à remoção."
  else
    echo "- \`${legacy_git_tag}\` já não existe no remoto."
  fi
} | tee -a "$report_file"

if [[ "$mode" == "--apply" ]]; then
  removed_count=0
  while IFS=$'\t' read -r package version_id created_at tags protected_tags; do
    [[ -n "$protected_tags" ]] && continue
    gh api --method DELETE \
      -H "X-GitHub-Api-Version: 2022-11-28" \
      "/orgs/${owner}/packages/container/${package}/versions/${version_id}"
    echo "Removida ${package}/${version_id}."
    removed_count=$((removed_count + 1))
  done <"$candidates_file"

  if [[ -n "$remote_tag_sha" ]]; then
    git push origin ":refs/tags/${legacy_git_tag}"
  fi

  {
    echo
    echo "## Resultado"
    echo
    echo "Foram removidas ${removed_count} versões GHCR exclusivamente legadas."
    echo "Foram preservadas ${preserved_count} versões com aliases protegidos."
    echo "A tag Git legada foi removida quando ainda existente."
  } | tee -a "$report_file"
else
  {
    echo
    echo "## Resultado"
    echo
    echo "Auditoria concluída sem alterações remotas."
  } | tee -a "$report_file"
fi
