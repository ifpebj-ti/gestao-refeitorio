#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly deploy_script="${project_dir}/scripts/deploy-proxy.sh"
readonly test_root="$(mktemp -d)"

trap 'rm -rf "$test_root"' EXIT

fail() {
  echo "FALHA: $*" >&2
  exit 1
}

create_tree() {
  local directory="$1"
  local marker="$2"
  mkdir -p "$directory/errors"
  for file in docker-compose.yml nginx.waf.conf modsec-exclusions.conf custom-rules.conf; do
    printf '%s:%s\n' "$marker" "$file" > "${directory}/${file}"
  done
  printf '%s:erro\n' "$marker" > "${directory}/errors/generic.json"
}

create_mocks() {
  local bin_dir="$1"
  mkdir -p "$bin_dir"

  cat > "${bin_dir}/docker" <<'MOCK'
#!/usr/bin/env bash
set -Eeuo pipefail
printf '%s\n' "$*" >> "$MOCK_DOCKER_LOG"
exit 0
MOCK

  cat > "${bin_dir}/curl" <<'MOCK'
#!/usr/bin/env bash
set -Eeuo pipefail
if [[ "$TEST_SCENARIO" == rollback ]]; then
  exit 22
fi
exit 0
MOCK
  chmod +x "${bin_dir}/docker" "${bin_dir}/curl"
}

run_scenario() {
  local scenario="$1"
  local scenario_dir="${test_root}/${scenario}"
  local source_dir="${scenario_dir}/source"
  local target_dir="${scenario_dir}/target"
  local backup_root="${scenario_dir}/backups"
  local bin_dir="${scenario_dir}/bin"
  local docker_log="${scenario_dir}/docker.log"
  local output="${scenario_dir}/output.log"

  create_tree "$source_dir" novo
  create_tree "$target_dir" anterior
  create_mocks "$bin_dir"

  set +e
  PATH="${bin_dir}:${PATH}" \
    TEST_SCENARIO="$scenario" \
    MOCK_DOCKER_LOG="$docker_log" \
    bash "$deploy_script" "$source_dir" "$target_dir" "$backup_root" >"$output" 2>&1
  local exit_code=$?
  set -e

  if [[ "$scenario" == success ]]; then
    if [[ "$exit_code" -ne 0 ]]; then
      cat "$output" >&2
      fail "deploy bem-sucedido terminou com código $exit_code"
    fi
    grep -Fq 'novo:nginx.waf.conf' "$target_dir/nginx.waf.conf" \
      || fail "configuração candidata não foi instalada"
    [[ "$(grep -c -- '--force-recreate proxy' "$docker_log")" -eq 1 ]] \
      || fail "proxy deveria ser recriado uma vez no sucesso"
    grep -Fq 'Proxy aplicado e validado.' "$output" \
      || fail "confirmação do deploy do proxy ausente"
  else
    [[ "$exit_code" -ne 0 ]] || fail "falha de saúde deveria encerrar com erro"
    grep -Fq 'anterior:nginx.waf.conf' "$target_dir/nginx.waf.conf" \
      || fail "rollback não restaurou a configuração anterior"
    [[ "$(grep -c -- '--force-recreate proxy' "$docker_log")" -eq 2 ]] \
      || fail "proxy deveria ser recriado na aplicação e no rollback"
    grep -Fq 'Configuração anterior do proxy restaurada.' "$output" \
      || fail "confirmação do rollback do proxy ausente"
  fi

  echo "OK: ${scenario}"
}

run_scenario success
run_scenario rollback

echo "Todos os cenários de deploy do proxy passaram."
