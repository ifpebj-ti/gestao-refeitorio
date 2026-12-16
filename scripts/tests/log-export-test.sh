#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly exporter="${project_dir}/scripts/export-logs-oci.sh"
readonly lifecycle_policy="${project_dir}/infra/oci/log-lifecycle-policy.json"
readonly systemd_service="${project_dir}/infra/systemd/gestao-log-export.service"
readonly test_dir="$(mktemp -d)"
readonly fake_bin="${test_dir}/bin"
readonly state_dir="${test_dir}/state"
readonly temp_dir="${test_dir}/tmp"
readonly captured_dir="${test_dir}/captured"

cleanup() { rm -rf -- "$test_dir"; }
trap cleanup EXIT
mkdir -p "$fake_bin" "$state_dir" "$temp_dir" "$captured_dir"

fail() { echo "FALHA: $*" >&2; exit 1; }

cat >"${fake_bin}/docker" <<'EOF'
#!/usr/bin/env bash
set -Eeuo pipefail
if [[ "$1" == "ps" ]]; then
  service=""
  for argument in "$@"; do
    [[ "$argument" == label=com.docker.compose.service=* ]] && service="${argument##*=}"
  done
  [[ -n "$service" ]] && printf 'container-%s\n' "$service"
elif [[ "$1" == "logs" ]]; then
  printf '%s log de teste\n' "${*: -1}"
else
  exit 1
fi
EOF

cat >"${fake_bin}/journalctl" <<'EOF'
#!/usr/bin/env bash
printf 'journal da VM\n'
EOF

cat >"${fake_bin}/hostname" <<'EOF'
#!/usr/bin/env bash
printf 'vm-teste\n'
EOF

cat >"${fake_bin}/flock" <<'EOF'
#!/usr/bin/env bash
exit 0
EOF

cat >"${fake_bin}/install" <<'EOF'
#!/usr/bin/env bash
set -Eeuo pipefail
paths=()
skip_next=0
for argument in "$@"; do
  if (( skip_next )); then skip_next=0; continue; fi
  case "$argument" in
    -d) ;;
    -m) skip_next=1 ;;
    *) paths+=("$argument") ;;
  esac
done
mkdir -p "${paths[@]}"
EOF

cat >"${fake_bin}/chmod" <<'EOF'
#!/usr/bin/env bash
exit 0
EOF

cat >"${fake_bin}/oci" <<'EOF'
#!/usr/bin/env bash
set -Eeuo pipefail
[[ "${OCI_FAKE_FAIL:-0}" != "1" ]] || exit 55
file=""
name=""
while (( $# > 0 )); do
  case "$1" in
    --file) file="$2"; shift 2 ;;
    --name) name="$2"; shift 2 ;;
    *) shift ;;
  esac
done
[[ -n "$file" && -n "$name" ]]
printf '%s\n' "$name" >>"${OCI_CALLS_FILE}"
cp "$file" "${OCI_CAPTURE_DIR}/$(basename "$file")"
EOF
chmod +x "${fake_bin}"/*

run_exporter() {
  PATH="${fake_bin}:${PATH}" \
  OCI_LOG_BUCKET=logs-producao \
  OCI_LOG_RETENTION_DAYS="${OCI_LOG_RETENTION_DAYS:-90}" \
  OCI_CALLS_FILE="${test_dir}/oci-calls.txt" \
  OCI_CAPTURE_DIR="$captured_dir" \
  LOG_EXPORT_STATE_DIR="$state_dir" \
  LOG_EXPORT_TMP_DIR="$temp_dir" \
  bash "$exporter"
}

run_exporter
[[ -s "${state_dir}/cursor.utc" ]] || fail "cursor não foi salvo depois do upload"
[[ "$(wc -l <"${test_dir}/oci-calls.txt")" -eq 2 ]] || fail "arquivo e checksum não foram enviados"

archive="$(find "$captured_dir" -maxdepth 1 -name '*.tar.gz' -print -quit)"
[[ -n "$archive" ]] || fail "arquivo compactado não foi capturado"
for expected in nginx-access-error.log backend.log frontend.log postgres.log vm-journal.log intervalo.txt; do
  tar -tzf "$archive" | grep -Fq "./${expected}" || fail "${expected} ausente do pacote"
done
tar -xOzf "$archive" ./nginx-access-error.log | grep -Fq 'container-proxy log de teste' ||
  fail "logs do Nginx não foram exportados"

printf '2025-01-01T00:00:00Z\n' >"${state_dir}/cursor.utc"
if OCI_FAKE_FAIL=1 run_exporter >/dev/null 2>&1; then
  fail "falha no Object Storage deveria interromper a execução"
fi
[[ "$(<"${state_dir}/cursor.utc")" == '2025-01-01T00:00:00Z' ]] ||
  fail "cursor avançou mesmo com falha no upload"

if OCI_LOG_RETENTION_DAYS=89 run_exporter >/dev/null 2>&1; then
  fail "retenção inferior a 90 dias deveria ser recusada"
fi

node -e '
  const policy = JSON.parse(require("node:fs").readFileSync(process.argv[1], "utf8"));
  const rule = policy.find((item) =>
    item.action === "DELETE" &&
    item.isEnabled === true &&
    item.target === "objects" &&
    item.timeUnit === "DAYS" &&
    item.timeAmount >= 90 &&
    item.objectNameFilter?.inclusionPrefixes?.includes("logs/producao/")
  );
  if (!rule) process.exit(1);
' "$lifecycle_policy" || fail "política OCI não preserva o prefixo pelo prazo mínimo"

grep -Fq 'PrivateTmp=true' "$systemd_service" ||
  fail "serviço deve manter temporários isolados"
grep -Fq 'StateDirectory=gestao-refeitorio-log-export' "$systemd_service" ||
  fail "systemd deve preparar o diretório persistente do cursor"
if grep -Eq '^ReadWritePaths=.*var/tmp' "$systemd_service"; then
  fail "subdiretório do PrivateTmp não pode ser usado em ReadWritePaths"
fi

echo "OK: exportação externa mantém intervalo, evidências e retenção mínima"
