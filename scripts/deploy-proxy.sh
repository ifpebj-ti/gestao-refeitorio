#!/usr/bin/env bash
set -Eeuo pipefail

readonly source_dir="${1:-/opt/gestao-refeitorio/nginx}"
readonly target_dir="${2:-/opt/gestao-refeitorio-proxy}"
readonly backup_root="${3:-/opt/gestao-refeitorio-proxy-backups}"
readonly domain="gestao-refeitorio-ifpe.duckdns.org"
readonly stamp="$(date -u +%Y%m%dT%H%M%SZ)"
readonly backup_dir="${backup_root}/${stamp}"
readonly -a managed_files=(
  docker-compose.yml
  nginx.waf.conf
  modsec-exclusions.conf
  custom-rules.conf
  errors/generic.json
)

compose_at() {
  local directory="$1"
  shift
  docker compose \
    --project-directory "$directory" \
    -f "$directory/docker-compose.yml" \
    "$@"
}

wait_for_proxy_ready() {
  local directory="$1"
  local max_attempts="${PROXY_READY_ATTEMPTS:-30}"
  local delay_seconds="${PROXY_READY_DELAY_SECONDS:-2}"

  [[ "$max_attempts" =~ ^[1-9][0-9]*$ ]] || {
    echo "PROXY_READY_ATTEMPTS deve ser um inteiro positivo." >&2
    return 1
  }
  [[ "$delay_seconds" =~ ^[0-9]+$ ]] || {
    echo "PROXY_READY_DELAY_SECONDS deve ser um inteiro não negativo." >&2
    return 1
  }

  for ((attempt = 1; attempt <= max_attempts; attempt++)); do
    if compose_at "$directory" exec -T proxy nginx -t >/dev/null 2>&1; then
      echo "Proxy pronto após ${attempt} tentativa(s)."
      return 0
    fi

    if (( attempt < max_attempts )); then
      echo "Aguardando inicialização do proxy (${attempt}/${max_attempts})..."
      sleep "$delay_seconds"
    fi
  done

  echo "O proxy não ficou pronto após ${max_attempts} tentativas." >&2
  compose_at "$directory" logs --tail 100 proxy >&2 || true
  return 1
}

for file in "${managed_files[@]}"; do
  [[ -s "${source_dir}/${file}" ]] || {
    echo "Arquivo obrigatório do proxy ausente ou vazio: ${source_dir}/${file}" >&2
    exit 1
  }
done

# Valida o candidato antes de tocar na configuração ativa. O comando `run`
# não publica as portas do serviço e usa os certificados já presentes na VM.
compose_at "$source_dir" config --quiet
compose_at "$source_dir" run --rm --no-deps proxy nginx -t

mkdir -p "$backup_dir" "$target_dir/errors"
for file in "${managed_files[@]}"; do
  if [[ -f "${target_dir}/${file}" ]]; then
    mkdir -p "$(dirname "${backup_dir}/${file}")"
    cp -f "${target_dir}/${file}" "${backup_dir}/${file}"
  fi
done

configuration_changed=false
rollback_proxy() {
  local exit_code=$?
  trap - ERR

  if [[ "$configuration_changed" == true ]]; then
    echo "Aplicação do proxy falhou; restaurando a configuração anterior." >&2
    for file in "${managed_files[@]}"; do
      if [[ -f "${backup_dir}/${file}" ]]; then
        mkdir -p "$(dirname "${target_dir}/${file}")"
        cp -f "${backup_dir}/${file}" "${target_dir}/${file}"
      else
        rm -f "${target_dir}/${file}"
      fi
    done
    compose_at "$target_dir" config --quiet
    compose_at "$target_dir" run --rm --no-deps proxy nginx -t
    compose_at "$target_dir" up -d --force-recreate proxy
    wait_for_proxy_ready "$target_dir"
    echo "Configuração anterior do proxy restaurada." >&2
  fi

  exit "$exit_code"
}
trap rollback_proxy ERR

configuration_changed=true
for file in "${managed_files[@]}"; do
  mkdir -p "$(dirname "${target_dir}/${file}")"
  cp -f "${source_dir}/${file}" "${target_dir}/${file}"
done

compose_at "$target_dir" config --quiet
compose_at "$target_dir" run --rm --no-deps proxy nginx -t
compose_at "$target_dir" up -d --force-recreate proxy
wait_for_proxy_ready "$target_dir"

curl --noproxy '*' --fail --silent --show-error --max-time 20 \
  --resolve "${domain}:443:127.0.0.1" \
  "https://${domain}/healthz" >/dev/null

trap - ERR
echo "Proxy aplicado e validado. Backup anterior: ${backup_dir}."
