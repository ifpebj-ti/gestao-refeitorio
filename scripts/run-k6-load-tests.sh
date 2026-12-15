#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
readonly scenario="${1:-smoke}"
readonly project_name="${K6_PROJECT_NAME:-gestao-k6}"
readonly backend_port="${K6_BACKEND_PORT:-18080}"
readonly k6_image="${K6_IMAGE:-grafana/k6:2.4.0@sha256:d41bb79cd8de5a7ad619b53570e3712633e8bff0937010a5c6c57a4747e7a276}"
readonly timestamp="$(date -u +%Y%m%dT%H%M%SZ)"
readonly output_dir="${K6_OUTPUT_DIR:-${project_dir}/tests/k6/resultados/execucao-${timestamp}}"
readonly compose_args=(-p "$project_name" -f "$project_dir/docker-compose.yml" -f "$project_dir/docker-compose.k6.yml")

docker_project_dir="$project_dir"
docker_output_dir="$output_dir"
if [[ "$(uname -s)" == MINGW* ]]; then
  docker_project_dir="$(cygpath -m "$project_dir")"
  docker_output_dir="$(cygpath -m "$output_dir")"
fi
readonly docker_project_dir docker_output_dir

case "$scenario" in
  smoke|carga|pico|full) ;;
  *) echo "Cenário inválido: ${scenario}. Use smoke, carga, pico ou full." >&2; exit 2 ;;
esac

[[ -f "${project_dir}/.env" ]] || {
  echo "Crie ${project_dir}/.env a partir do .env.example antes de executar." >&2
  exit 2
}

mkdir -p "$output_dir"
readonly resources_file="${output_dir}/recursos.csv"
printf 'timestamp|fluxo_cenario|container|cpu_percent|memory_usage_and_limit|memory_percent\n' > "$resources_file"

cleanup() {
  if [[ "${KEEP_K6_ENV:-false}" != "true" ]]; then
    docker compose "${compose_args[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

cd "$project_dir"
K6_BACKEND_PORT="$backend_port" docker compose "${compose_args[@]}" up -d --build db backend

healthy=false
for _ in $(seq 1 90); do
  if curl --fail --silent "http://127.0.0.1:${backend_port}/actuator/health" >/dev/null; then
    healthy=true
    break
  fi
  sleep 2
done
[[ "$healthy" == true ]] || {
  docker compose "${compose_args[@]}" logs --no-color backend db > "${output_dir}/compose.log"
  echo "Backend não ficou saudável; consulte ${output_dir}/compose.log." >&2
  exit 1
}

docker compose "${compose_args[@]}" exec -T db sh -c \
  'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < "${project_dir}/tests/k6/usuarios-carga.sql"

{
  echo "data_utc=${timestamp}"
  echo "git_sha=$(git rev-parse HEAD 2>/dev/null || echo desconhecido)"
  echo "cenario=${scenario}"
  echo "backend_port=${backend_port}"
  echo "k6_image=${k6_image}"
  echo "docker=$(docker version --format '{{.Server.Version}}' 2>/dev/null || echo desconhecido)"
  echo "host=$(uname -a)"
} > "${output_dir}/execucao.txt"

readonly backend_id="$(docker compose "${compose_args[@]}" ps -q backend)"
readonly db_id="$(docker compose "${compose_args[@]}" ps -q db)"

monitor_resources() {
  local run_name="$1"
  local process_id="$2"
  while kill -0 "$process_id" 2>/dev/null; do
    local now
    now="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    docker stats --no-stream --format \
      "${now}|${run_name}|{{.Name}}|{{.CPUPerc}}|{{.MemUsage}}|{{.MemPerc}}" \
      "$backend_id" "$db_id" >> "$resources_file" 2>/dev/null || true
    sleep 2
  done
}

run_test() {
  local flow="$1"
  local selected_scenario="$2"
  local run_name="${flow}-${selected_scenario}"
  local status=0

  echo "Executando ${run_name}."
  MSYS_NO_PATHCONV=1 docker run --rm \
    --add-host=host.docker.internal:host-gateway \
    --volume "${docker_project_dir}/tests/k6:/scripts:ro" \
    --volume "${docker_output_dir}:/results" \
    --env "BASE_URL=http://host.docker.internal:${backend_port}" \
    --env "K6_CENARIO=${selected_scenario}" \
    --env "K6_RESULTS_DIR=/results" \
    "$k6_image" run "/scripts/${flow}.js" > "${output_dir}/${run_name}.log" 2>&1 &
  local k6_pid=$!
  monitor_resources "$run_name" "$k6_pid" &
  local monitor_pid=$!

  wait "$k6_pid" || status=$?
  wait "$monitor_pid" || true
  cat "${output_dir}/${run_name}.log"

  if [[ "$status" -ne 0 && "$selected_scenario" != "pico" ]]; then
    echo "${run_name} falhou com código ${status}." >&2
    return "$status"
  fi
  if [[ "$status" -ne 0 ]]; then
    echo "${run_name} excedeu thresholds diagnósticos (código ${status})."
  fi
}

scenarios=("$scenario")
[[ "$scenario" == "full" ]] && scenarios=(smoke carga pico)

suite_status=0
for selected_scenario in "${scenarios[@]}"; do
  for flow in login leitura escrita; do
    run_test "$flow" "$selected_scenario" || suite_status=$?
  done
done

node "${project_dir}/scripts/generate-k6-report.mjs" "$output_dir" "${output_dir}/relatorio.md"
echo "Evidências gravadas em ${output_dir}."
exit "$suite_status"
