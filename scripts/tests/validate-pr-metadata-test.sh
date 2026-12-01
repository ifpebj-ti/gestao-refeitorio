#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly validator="${project_dir}/scripts/validate-pr-metadata.sh"

expect_success() {
  local label="$1"
  shift
  env "$@" bash "$validator" >/dev/null || {
    echo "FALHA: cenário deveria passar: $label" >&2
    exit 1
  }
}

expect_failure() {
  local label="$1"
  shift
  if env "$@" bash "$validator" >/dev/null 2>&1; then
    echo "FALHA: cenário deveria falhar: $label" >&2
    exit 1
  fi
}

expect_success "feat com Closes" \
  PR_ACTOR=KauanneC \
  'PR_TITLE=feat(devsecops): valida metadados do PR' \
  'PR_BODY=Implementa o gate. Closes #510' \
  PR_BRANCH=feat/governanca-pr

expect_success "fix com Refs" \
  PR_ACTOR=pessoa \
  'PR_TITLE=fix: corrige validação' \
  'PR_BODY=Refs #20' \
  PR_BRANCH=fix/corrige-validacao

expect_success "Dependabot" \
  'PR_ACTOR=dependabot[bot]' \
  'PR_TITLE=Bump package' \
  PR_BODY= \
  PR_BRANCH=dependabot/maven/backend

expect_success "Release Please" \
  'PR_ACTOR=github-actions[bot]' \
  'PR_TITLE=chore(main): release 1.0.0' \
  PR_BODY= \
  PR_BRANCH=release-please--branches--main--components--gestao-refeitorio

expect_failure "sem issue" \
  PR_ACTOR=pessoa \
  'PR_TITLE=feat: funcionalidade' \
  'PR_BODY=Sem vínculo' \
  PR_BRANCH=feat/funcionalidade

expect_failure "placeholder do template" \
  PR_ACTOR=pessoa \
  'PR_TITLE=feat: funcionalidade' \
  'PR_BODY=Closes #' \
  PR_BRANCH=feat/funcionalidade

expect_failure "título inválido" \
  PR_ACTOR=pessoa \
  'PR_TITLE=Adiciona funcionalidade' \
  'PR_BODY=Closes #510' \
  PR_BRANCH=feat/funcionalidade

expect_failure "branch inválida" \
  PR_ACTOR=pessoa \
  'PR_TITLE=feat: funcionalidade' \
  'PR_BODY=Closes #510' \
  PR_BRANCH=funcionalidade-sem-prefixo

echo "Convenções de PR e branch validadas."
