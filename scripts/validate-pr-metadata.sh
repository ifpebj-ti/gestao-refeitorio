#!/usr/bin/env bash
set -Eeuo pipefail

readonly actor="${PR_ACTOR:-}"
readonly title="${PR_TITLE:-}"
readonly body="${PR_BODY:-}"
readonly branch="${PR_BRANCH:-}"

fail() {
  echo "::error title=Governança do PR::$*" >&2
  exit 1
}

if [[ "$actor" == "dependabot[bot]" || "$branch" == dependabot/* ]]; then
  echo "PR do Dependabot dispensado das convenções humanas."
  exit 0
fi

if [[ "$branch" == release-please--branches--* ]]; then
  echo "PR do Release Please dispensado das convenções humanas."
  exit 0
fi

[[ "$title" =~ ^(feat|fix|docs|style|refactor|perf|test|build|ci|chore|revert)(\([a-z0-9._/-]+\))?(!)?:[[:space:]].+ ]] \
  || fail "título fora do padrão Conventional Commits: ${title:-vazio}"

[[ "$branch" =~ ^(feat|feature|fix|chore|ci|docs|test|hotfix|refactor|perf|build|revert)/[a-z0-9]+([a-z0-9-]*[a-z0-9])?$ ]] \
  || fail "branch fora do padrão documentado: ${branch:-vazia}"

if ! grep -Eiq '(^|[^[:alnum:]])(closes|fixes|refs)[[:space:]]+#[0-9]+([^0-9]|$)' <<<"$body"; then
  fail "descrição deve vincular uma issue com Closes #n, Fixes #n ou Refs #n"
fi

echo "Título, branch e vínculo com issue validados."
