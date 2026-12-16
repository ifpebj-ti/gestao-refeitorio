#!/usr/bin/env bash
set -Eeuo pipefail

readonly source_dir="${1:-/opt/gestao-refeitorio}"
readonly config_dir="/etc/gestao-refeitorio"
readonly config_file="${config_dir}/log-export.env"

[[ "${EUID}" -eq 0 ]] || { echo "Execute como root." >&2; exit 1; }
[[ -f "${source_dir}/export-logs-oci.sh" ]] || {
  echo "Script ausente: ${source_dir}/export-logs-oci.sh" >&2
  exit 1
}

for command_name in docker oci systemctl; do
  command -v "$command_name" >/dev/null 2>&1 || {
    echo "Comando obrigatório ausente: ${command_name}" >&2
    exit 1
  }
done

install -m 0750 "${source_dir}/export-logs-oci.sh" /usr/local/sbin/gestao-export-logs
install -m 0644 "${source_dir}/systemd/gestao-log-export.service" /etc/systemd/system/
install -m 0644 "${source_dir}/systemd/gestao-log-export.timer" /etc/systemd/system/
install -d -m 0750 "$config_dir"
install -d -m 0700 /var/lib/gestao-refeitorio-log-export /var/tmp/gestao-refeitorio-log-export

if [[ ! -f "$config_file" ]]; then
  install -m 0600 "${source_dir}/systemd/log-export.env.example" "$config_file"
  echo "Configure OCI_LOG_BUCKET em ${config_file} e execute este instalador novamente." >&2
  exit 2
fi

if ! grep -Eq '^OCI_LOG_BUCKET=..+' "$config_file" || grep -Fq 'bucket-privado-de-logs' "$config_file"; then
  echo "OCI_LOG_BUCKET ainda não foi configurado em ${config_file}." >&2
  exit 2
fi

systemctl daemon-reload
systemctl enable --now gestao-log-export.timer
systemctl start gestao-log-export.service
systemctl --no-pager status gestao-log-export.timer
