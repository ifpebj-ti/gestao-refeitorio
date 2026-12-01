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
    compose_at "$target_dir" exec -T proxy nginx -t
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
compose_at "$target_dir" exec -T proxy nginx -t

curl --noproxy '*' --fail --silent --show-error --max-time 20 \
  --resolve "${domain}:443:127.0.0.1" \
  "https://${domain}/healthz" >/dev/null

trap - ERR
echo "Proxy aplicado e validado. Backup anterior: ${backup_dir}."
