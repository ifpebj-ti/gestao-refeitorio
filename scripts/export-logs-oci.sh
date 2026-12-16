#!/usr/bin/env bash
set -Eeuo pipefail

readonly bucket="${OCI_LOG_BUCKET:?OCI_LOG_BUCKET deve informar o bucket privado de logs}"
readonly namespace="${OCI_LOG_NAMESPACE:-}"
readonly object_prefix="${OCI_LOG_PREFIX:-logs/producao}"
readonly retention_days="${OCI_LOG_RETENTION_DAYS:-90}"
readonly initial_lookback_minutes="${LOG_EXPORT_INITIAL_LOOKBACK_MINUTES:-10}"
readonly state_dir="${LOG_EXPORT_STATE_DIR:-/var/lib/gestao-refeitorio-log-export}"
readonly temp_dir="${LOG_EXPORT_TMP_DIR:-/var/tmp/gestao-refeitorio-log-export}"
readonly cursor_file="${state_dir}/cursor.utc"
readonly lock_file="${state_dir}/export.lock"

fail() { echo "FALHA: $*" >&2; exit 1; }
log() { echo "[log-export] $*" >&2; }

[[ "$retention_days" =~ ^[0-9]+$ ]] || fail "OCI_LOG_RETENTION_DAYS deve ser um número inteiro"
(( retention_days >= 90 )) || fail "a retenção externa deve ser de no mínimo 90 dias"
[[ "$initial_lookback_minutes" =~ ^[0-9]+$ ]] || fail "LOG_EXPORT_INITIAL_LOOKBACK_MINUTES deve ser um número inteiro"

for command_name in docker oci tar sha256sum flock journalctl date hostname mktemp; do
  command -v "$command_name" >/dev/null 2>&1 || fail "comando obrigatório ausente: ${command_name}"
done

install -d -m 0700 "$state_dir" "$temp_dir"
exec 9>"$lock_file"
if ! flock -n 9; then
  log "outra exportação ainda está em execução; esta rodada foi ignorada"
  exit 0
fi

readonly until_utc="$(date -u '+%Y-%m-%dT%H:%M:%SZ')"
if [[ -s "$cursor_file" ]]; then
  readonly since_utc="$(<"$cursor_file")"
  [[ "$since_utc" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z$ ]] ||
    fail "cursor inválido em ${cursor_file}"
else
  readonly since_utc="$(date -u -d "${initial_lookback_minutes} minutes ago" '+%Y-%m-%dT%H:%M:%SZ')"
fi

readonly work_dir="$(mktemp -d "${temp_dir}/run.XXXXXX")"
cleanup() { rm -rf -- "$work_dir"; }
trap cleanup EXIT

container_id() {
  local project="$1"
  local service="$2"
  docker ps \
    --filter "label=com.docker.compose.project=${project}" \
    --filter "label=com.docker.compose.service=${service}" \
    --format '{{.ID}}' | head -n 1
}

capture_container() {
  local project="$1"
  local service="$2"
  local output_name="$3"
  local id
  id="$(container_id "$project" "$service")"
  [[ -n "$id" ]] || fail "container ${project}/${service} não está em execução"
  docker logs --timestamps --since "$since_utc" --until "$until_utc" "$id" \
    >"${work_dir}/${output_name}" 2>&1
}

# O proxy Nginx oficial encaminha access.log para stdout e error.log para stderr.
# `docker logs` preserva ambos no arquivo abaixo antes de enviá-los para fora da VM.
capture_container gestao-refeitorio-proxy proxy nginx-access-error.log
capture_container gestao-refeitorio backend backend.log
capture_container gestao-refeitorio frontend frontend.log
capture_container gestao-refeitorio db postgres.log
journalctl --since "$since_utc" --until "$until_utc" --output short-iso --no-pager \
  >"${work_dir}/vm-journal.log"

readonly host_name="$(hostname -s | tr -cd '[:alnum:]._-')"
readonly archive_stamp="$(date -u '+%Y%m%dT%H%M%SZ')"
readonly archive_name="logs-${host_name:-vm}-${archive_stamp}.tar.gz"
readonly archive_path="${temp_dir}/${archive_name}"
readonly checksum_path="${archive_path}.sha256"
trap 'rm -rf -- "$work_dir"; rm -f -- "$archive_path" "$checksum_path"' EXIT

cat >"${work_dir}/intervalo.txt" <<EOF
inicio_utc=${since_utc}
fim_utc=${until_utc}
host=${host_name:-vm}
retencao_minima_dias=${retention_days}
EOF

tar -czf "$archive_path" -C "$work_dir" .
(
  cd "$temp_dir"
  sha256sum "$archive_name" >"${archive_name}.sha256"
)

readonly date_path="$(date -u '+%Y/%m/%d')"
readonly object_name="${object_prefix}/${host_name:-vm}/${date_path}/${archive_name}"
oci_args=(os object put --auth instance_principal --bucket-name "$bucket" --force)
if [[ -n "$namespace" ]]; then
  oci_args+=(--namespace-name "$namespace")
fi

oci "${oci_args[@]}" --file "$archive_path" --name "$object_name" \
  --content-type application/gzip >/dev/null
oci "${oci_args[@]}" --file "$checksum_path" --name "${object_name}.sha256" \
  --content-type text/plain >/dev/null

cursor_tmp="${cursor_file}.tmp"
printf '%s\n' "$until_utc" >"$cursor_tmp"
chmod 0600 "$cursor_tmp"
mv -f -- "$cursor_tmp" "$cursor_file"
log "intervalo ${since_utc}..${until_utc} enviado para ${bucket}/${object_name}"
