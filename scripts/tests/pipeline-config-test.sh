#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly ci="${project_dir}/.github/workflows/ci.yml"
readonly security="${project_dir}/.github/workflows/security.yml"
readonly cd="${project_dir}/.github/workflows/cd.yml"
readonly load_test="${project_dir}/.github/workflows/load-test.yml"
readonly legacy_cleanup_workflow="${project_dir}/.github/workflows/cleanup-legacy-artifacts.yml"
readonly legacy_pipeline="${project_dir}/.github/workflows/pipeline.yml"
readonly dependabot="${project_dir}/.github/dependabot.yml"
readonly compose_prod="${project_dir}/docker-compose.prod.yml"
readonly compose_dev="${project_dir}/docker-compose.dev.yml"
readonly compose_dast="${project_dir}/docker-compose.dast.yml"
readonly backend_pom="${project_dir}/backend/pom.xml"
readonly backend_dockerfile="${project_dir}/backend/Dockerfile"
readonly frontend_package="${project_dir}/frontend/package.json"
readonly frontend_dockerfile="${project_dir}/frontend/Dockerfile"
readonly frontend_vitest="${project_dir}/frontend/vitest.config.ts"
readonly frontend_next_config="${project_dir}/frontend/next.config.js"
readonly backend_prod_config="${project_dir}/backend/src/main/resources/application-prod.yml"
readonly production_security_smoke="${project_dir}/scripts/tests/production-security-smoke-test.sh"
readonly badge_generator="${project_dir}/scripts/generate-coverage-badges.mjs"
readonly badge_publisher="${project_dir}/scripts/publish-coverage-badges.sh"
readonly workflow_waiter="${project_dir}/scripts/wait-for-workflow.sh"
readonly deploy_script="${project_dir}/scripts/deploy-remote.sh"
readonly pr_validator="${project_dir}/scripts/validate-pr-metadata.sh"
readonly deploy_proxy_script="${project_dir}/scripts/deploy-proxy.sh"
readonly log_exporter="${project_dir}/scripts/export-logs-oci.sh"
readonly log_export_test="${project_dir}/scripts/tests/log-export-test.sh"
readonly external_logs_doc="${project_dir}/docs/LOGS_EXTERNOS_OCI.md"
readonly legacy_cleanup_script="${project_dir}/scripts/cleanup-legacy-artifacts.sh"
readonly readme="${project_dir}/README.md"
readonly zap_rules="${project_dir}/.zap/rules.tsv"
readonly zap_ephemeral_rules="${project_dir}/.zap/rules-ephemeral.tsv"
readonly codeowners="${project_dir}/.github/CODEOWNERS"
readonly contributing="${project_dir}/CONTRIBUTING.md"
readonly trivy_ignore="${project_dir}/.trivyignore.yaml"

fail() { echo "FALHA: $*" >&2; exit 1; }
assert_file_contains() {
  local file="$1"
  local expected="$2"
  grep -Fq -- "$expected" "$file" || fail "${file} não contém: ${expected}"
}

for workflow in "$ci" "$security" "$cd"; do
  [[ -s "$workflow" ]] || fail "workflow ausente: $workflow"
done
[[ -s "$load_test" ]] || fail "workflow de carga ausente: $load_test"
[[ -s "$legacy_cleanup_workflow" ]] || fail "workflow de limpeza legada ausente"
[[ ! -e "$legacy_pipeline" ]] || fail "workflow consolidado ainda existe"

assert_file_contains "$ci" "name: CI"
assert_file_contains "$security" "name: Security"
assert_file_contains "$cd" "name: CD / Release"
assert_file_contains "$ci" "name: CI / Required"
assert_file_contains "$security" "name: Security / Required"
assert_file_contains "$load_test" "name: Load Test / k6"
assert_file_contains "$load_test" "workflow_dispatch:"
assert_file_contains "$load_test" "scripts/run-k6-load-tests.sh"
assert_file_contains "$load_test" "Upload load-test evidence"
assert_file_contains "$project_dir/scripts/run-k6-load-tests.sh" "grafana/k6:2.4.0@sha256:d41bb79cd8de5a7ad619b53570e3712633e8bff0937010a5c6c57a4747e7a276"
if grep -Eq '^[[:space:]]+(push|pull_request|schedule):' "$load_test"; then
  fail "teste de carga deve executar somente por acionamento manual"
fi
assert_file_contains "$security" "name: Security / Governança do PR"
assert_file_contains "$security" "types: [opened, synchronize, reopened, edited]"
assert_file_contains "$security" 'cron: "0 6 * * *"'
assert_file_contains "$project_dir/backend/src/main/resources/application.yml" "validate-on-migrate: true"
assert_file_contains "$project_dir/scripts/deploy-remote.sh" "FlywayValidateMain"
assert_file_contains "$project_dir/backend/src/main/java/br/ifpe/gestaorefeitorio/FlywayValidateMain.java" '.ignoreMigrationPatterns("*:pending")'
assert_file_contains "$project_dir/scripts/configure-postgres-roles.sh" '-v db_name=\"\$POSTGRES_DB\"'
assert_file_contains "$project_dir/scripts/configure-postgres-roles.sh" 'GRANT CONNECT ON DATABASE :\"db_name\"'
assert_file_contains "$project_dir/backend/src/main/resources/application-prod.yml" 'username: ${DB_RUNTIME_USER}'
assert_file_contains "$project_dir/backend/src/main/resources/application-prod.yml" 'user: ${DB_MIGRATION_USER}'
assert_file_contains "$project_dir/docker-compose.prod.yml" "ssl=on"
assert_file_contains "$project_dir/docs/OBSERVABILIDADE.md" "SECURITY_READ_ANOMALY"
# Observabilidade (#548): o deploy reaplica o overlay do LGTM, a imagem traz o agente com checksum fixo
# e o exemplo de configuração identifica serviço e ambiente.
assert_file_contains "$deploy_script" 'compose_files+=(-f "$observability_overlay")'
assert_file_contains "$cd" "docker-compose.observabilidade.yml"
assert_file_contains "$backend_dockerfile" "sha256sum -c -"
assert_file_contains "$project_dir/.env.example" "# OTEL_SERVICE_NAME=gestao-refeitorio"
assert_file_contains "$project_dir/.env.example" "deployment.environment.name=producao"
# O overlay dos testes de carga desliga o limite de requisições e o alerta de leitura (#567): nunca vai ao servidor.
if grep -q "docker-compose.k6.yml" "$cd" "$deploy_script"; then
  fail "docker-compose.k6.yml não pode ser enviado nem usado no deploy"
fi
if grep -Eq "^[[:space:]]*-?[[:space:]]*OTEL_INSTRUMENTATION_HTTP_(SERVER|CLIENT)_CAPTURE_(REQUEST|RESPONSE)_HEADERS" \
    "$project_dir"/docker-compose*.yml "$project_dir/.env.example"; then
  fail "captura de cabeçalhos HTTP ligada na observabilidade: enviaria Authorization e cookies ao LGTM"
fi
assert_file_contains "$security" "scripts/validate-pr-metadata.sh"
assert_file_contains "$security" "needs: [governance, application, images, dast-ephemeral]"
assert_file_contains "$pr_validator" "Closes #n, Fixes #n ou Refs #n"
assert_file_contains "$pr_validator" "release-please--branches--"
assert_file_contains "$contributing" '| `feat/` |'
assert_file_contains "$security" 'gh workflow run cd.yml --ref main -f source_sha="$GITHUB_SHA"'
assert_file_contains "$security" '--repo "$GITHUB_REPOSITORY"'
assert_file_contains "$cd" 'gh workflow run security.yml --ref main -f run_dast=true'
assert_file_contains "$cd" '--repo "$GITHUB_REPOSITORY"'
assert_file_contains "$cd" 'bash scripts/wait-for-workflow.sh ci.yml'
assert_file_contains "$cd" 'bash scripts/wait-for-workflow.sh security.yml'

for workflow in "$ci" "$security" "$cd" "$load_test"; do
  if grep -E '^[[:space:]]*uses:' "$workflow" |
    grep -Ev 'uses:[[:space:]]+[^[:space:]@]+@[a-f0-9]{40}([[:space:]]+#.*)?$' >/dev/null; then
    fail "action sem pin por SHA em $workflow"
  fi
done

assert_file_contains "$ci" "name: CI / Frontend"
assert_file_contains "$ci" "name: CI / Backend"
assert_file_contains "$ci" "npm run test:coverage"
assert_file_contains "$ci" "mvn -B --no-transfer-progress clean verify"
assert_file_contains "$ci" "name: frontend-coverage-report"
assert_file_contains "$ci" "name: backend-coverage-report"
assert_file_contains "$ci" "node-version: 24"
assert_file_contains "$frontend_package" '"test:coverage": "vitest run --coverage"'
assert_file_contains "$frontend_vitest" '"json-summary"'
assert_file_contains "$frontend_vitest" "lines: 90"
assert_file_contains "$frontend_vitest" "statements: 85"
assert_file_contains "$frontend_vitest" "functions: 85"
assert_file_contains "$frontend_vitest" "branches: 90"
assert_file_contains "$backend_pom" "<artifactId>jacoco-maven-plugin</artifactId>"
assert_file_contains "$backend_pom" "<jacoco.minimo.linhas>0.90</jacoco.minimo.linhas>"
assert_file_contains "$backend_pom" '<minimum>${jacoco.minimo.linhas}</minimum>'

assert_file_contains "$ci" "Generate consolidated line and branch badges"
assert_file_contains "$ci" "Publish badges atomically"
assert_file_contains "$ci" "github.ref == 'refs/heads/main'"
assert_file_contains "$badge_generator" "coverage-lines.svg"
assert_file_contains "$badge_generator" "coverage-branches.svg"
assert_file_contains "$badge_publisher" 'branch="coverage-badges"'
assert_file_contains "$readme" "coverage-lines.svg"
assert_file_contains "$readme" "coverage-branches.svg"
assert_file_contains "$readme" "actions/workflows/ci.yml"
assert_file_contains "$readme" "actions/workflows/security.yml"
assert_file_contains "$readme" "actions/workflows/cd.yml"
assert_file_contains "$readme" "docs/QUALIDADE_CODIGO.md"

assert_file_contains "$security" "scripts/tests/deploy-remote-test.sh"
assert_file_contains "$security" "scripts/tests/deploy-proxy-test.sh"
assert_file_contains "$security" "scripts/tests/trivy-ignore-test.sh"
assert_file_contains "$security" "scripts/tests/coverage-badges-test.sh"
assert_file_contains "$security" "scripts/tests/code-quality-report-test.sh"
assert_file_contains "$security" "scripts/tests/workflow-wait-test.sh"
assert_file_contains "$security" "scripts/tests/nginx-config-test.sh"
assert_file_contains "$security" "scripts/tests/nginx-security-test.sh"
assert_file_contains "$security" "scripts/tests/log-export-test.sh"
assert_file_contains "$security" "scripts/tests/cleanup-legacy-artifacts-test.sh"
assert_file_contains "$security" "scripts/tests/security-test-data-cleanup-test.sh"
assert_file_contains "$legacy_cleanup_workflow" "packages: write"
assert_file_contains "$legacy_cleanup_workflow" "scripts/cleanup-legacy-artifacts.sh"
assert_file_contains "$legacy_cleanup_workflow" "retention-days: 90"
assert_file_contains "$legacy_cleanup_script" 'legacy_git_tag_sha="b14b17d3f8e45e70c4ca6d17d04ff8ae68e18b1f"'
assert_file_contains "$legacy_cleanup_script" 'protected_tags'
assert_file_contains "$legacy_cleanup_script" 'gh api --method DELETE'
assert_file_contains "$legacy_cleanup_script" 'identify-legacy-package-versions.mjs'
assert_file_contains "$security" "actions/dependency-review-action"
assert_file_contains "$security" "semgrep/semgrep:1.158.0"
assert_file_contains "$security" 'Trivy / ${{ matrix.app }} image (${{ matrix.platform }})'
assert_file_contains "$security" "Scan repository configuration and secrets"
assert_file_contains "$security" 'name: Security / Image ${{ matrix.app }} (${{ matrix.arch }})'
assert_file_contains "$security" "docker/setup-qemu-action@99012661954931238ded8c8b007157a8430204e1"
assert_file_contains "$security" "platform: linux/amd64"
assert_file_contains "$security" "platform: linux/arm64"
assert_file_contains "$security" 'platforms: ${{ matrix.platform }}'
assert_file_contains "$security" "Publish multi-architecture images by immutable revision"
assert_file_contains "$security" 'docker buildx imagetools inspect "$image:sha-$SHORT_SHA"'
assert_file_contains "$security" "for platform in linux/amd64 linux/arm64"
assert_file_contains "$cd" 'docker buildx imagetools inspect "$image:$VERSION"'
assert_file_contains "$security" "name: Security / DAST efêmero obrigatório"
assert_file_contains "$security" "name: Security / Monitor OWASP ZAP em produção"
assert_file_contains "$security" "needs: [application, images]"
assert_file_contains "$security" "DAST_RESULT: \${{ needs['dast-ephemeral'].result }}"
assert_file_contains "$security" "docker-compose.dast.yml"
assert_file_contains "$security" "Package approved AMD64 images for ephemeral DAST"
assert_file_contains "$security" "Download images approved by Trivy"
assert_file_contains "$security" "zstd -d --stdout dast-security-images.tar.zst | docker load"
assert_file_contains "$security" "DB_MIGRATION_USER=dast"
assert_file_contains "$security" "DB_RUNTIME_USER=dast"
assert_file_contains "$security" "DB_SSLMODE=disable"
assert_file_contains "$security" "up -d --no-build --wait --wait-timeout 300"
assert_file_contains "$security" "rules_file_name: .zap/rules-ephemeral.tsv"
assert_file_contains "$security" "fail_action: true"
assert_file_contains "$security" "fail_action: false"
assert_file_contains "$security" "allow_issue_writing: false"
assert_file_contains "$security" "artifact_name: zap-baseline-ephemeral-report"
assert_file_contains "$security" "artifact_name: zap-baseline-production-report"
assert_file_contains "$security" "zaproxy/action-baseline@de8ad967d3548d44ef623df22cf95c3b0baf8b25"
assert_file_contains "$security" "ghcr.io/zaproxy/zaproxy:stable@sha256:9624669db72f54d86c4b46a7064518bd9bf79d8c61a4c31befa9923489f328af"
assert_file_contains "$zap_rules" $'10038\tFAIL'
assert_file_contains "$zap_ephemeral_rules" $'10020\tFAIL'
assert_file_contains "$zap_ephemeral_rules" $'10038\tFAIL'
assert_file_contains "$compose_dast" 'SPRING_PROFILES_ACTIVE: prod'

assert_file_contains "$security" 'context: ./${{ matrix.app }}'
assert_file_contains "$security" 'cache-from: type=gha,scope=${{ matrix.app }}-${{ matrix.arch }}'
refresh_count="$(grep -Fc 'SECURITY_REFRESH=${{ github.run_id }}' "$security")"
[[ "$refresh_count" -eq 1 ]] || fail "SECURITY_REFRESH deve existir uma vez no build matricial"
if grep -Fq 'no-cache: true' "$security"; then
  fail "builds de segurança não devem invalidar completamente os caches"
fi
assert_file_contains "$security" "Wait for CI approval of this revision"
assert_file_contains "$security" "Sign approved commit images"
assert_file_contains "$workflow_waiter" "actions/workflows"

assert_file_contains "$cd" "needs.release.outputs.created == 'true'"
assert_file_contains "$cd" "needs.publish-release.result == 'success'"
assert_file_contains "$cd" "Verify Security signatures and promote image tags"
assert_file_contains "$cd" "Verify signed release images"
assert_file_contains "$cd" "security.yml@refs/heads/main"
assert_file_contains "$cd" "cd.yml@refs/heads/main"
assert_file_contains "$deploy_script" ".github/workflows/cd.yml@refs/heads/main"
if grep -Fq 'tag=sha-' "$cd"; then fail "deploy ainda possui fallback para imagem sha-*"; fi
assert_file_contains "$cd" "scripts/deploy-remote.sh"
assert_file_contains "$cd" "scripts/deploy-proxy.sh"
assert_file_contains "$cd" "scripts/export-logs-oci.sh"
assert_file_contains "$cd" "infra/systemd"
assert_file_contains "$cd" "infra/nginx"
assert_file_contains "$cd" 'bash /opt/gestao-refeitorio/deploy-remote.sh'
assert_file_contains "$cd" 'sudo -n bash /opt/gestao-refeitorio/deploy-proxy.sh'
assert_file_contains "$deploy_proxy_script" 'up -d --force-recreate proxy'
assert_file_contains "$deploy_proxy_script" 'wait_for_proxy_ready "$target_dir"'
assert_file_contains "$deploy_proxy_script" 'Configuração anterior do proxy restaurada.'
assert_file_contains "$log_exporter" 'OCI_LOG_RETENTION_DAYS:-90'
assert_file_contains "$log_exporter" 'retention_days >= 90'
assert_file_contains "$log_exporter" '--auth instance_principal'
assert_file_contains "$log_exporter" 'nginx-access-error.log'
assert_file_contains "$log_export_test" 'cursor avançou mesmo com falha no upload'
assert_file_contains "$external_logs_doc" 'preservar-logs-90-dias'
assert_file_contains "$external_logs_doc" 'logs/producao/<host>/'
assert_file_contains "$compose_prod" 'driver: local'
assert_file_contains "$project_dir/infra/nginx/docker-compose.yml" 'driver: local'
assert_file_contains "$project_dir/infra/nginx/nginx.waf.conf" 'access_log /dev/stdout combined;'
assert_file_contains "$project_dir/infra/nginx/nginx.waf.conf" 'error_log /dev/stderr warn;'
assert_file_contains "$cd" "environment:"
assert_file_contains "$cd" "name: production"
assert_file_contains "$cd" "Run production security smoke tests"
assert_file_contains "$cd" "production-security-smoke-report"
assert_file_contains "$cd" "if-no-files-found: ignore"
assert_file_contains "$production_security_smoke" "Swagger e Actuator não estão públicos"
assert_file_contains "$production_security_smoke" "Host, SNI e acesso direto por IP são negados"
assert_file_contains "$production_security_smoke" "portas internas 3000 e 8080 não estão expostas"
assert_file_contains "$production_security_smoke" "wait_for_edge_headers"
assert_file_contains "$production_security_smoke" "headers da borda não convergiram após o deploy"

if awk '
  /package-ecosystem:/ { ecosystem=$3 }
  /directory:/ && ecosystem == "docker" && $2 == "/" { found=1 }
  END { exit found ? 0 : 1 }
' "$dependabot"; then fail "Dependabot Docker ainda aponta para raiz sem Dockerfile"; fi
assert_file_contains "$dependabot" "directory: /frontend"
assert_file_contains "$dependabot" "directory: /backend"
assert_file_contains "$dependabot" "frontend-test-tooling:"

assert_file_contains "$compose_prod" 'APP_VERSION: ${IMAGE_TAG}'
assert_file_contains "$compose_dev" 'APP_VERSION: ${IMAGE_TAG:-dev}'
assert_file_contains "$backend_prod_config" 'server-header: ""'
assert_file_contains "$backend_prod_config" "include-stacktrace: never"
if grep -Eq 'Strict-Transport-Security|Content-Security-Policy|X-Frame-Options' "$frontend_next_config"; then
  fail "Next.js ainda emite headers cuja fonte de verdade deve ser a borda"
fi
assert_file_contains "$frontend_dockerfile" "ARG SECURITY_REFRESH=local"
assert_file_contains "$backend_dockerfile" "ARG SECURITY_REFRESH=local"
assert_file_contains "$frontend_dockerfile" "HEALTHCHECK"
assert_file_contains "$backend_dockerfile" "HEALTHCHECK"
if grep -Fq -- '--mount=type=cache,target=/root/.m2' "$backend_dockerfile"; then
  fail "dependências Maven do backend não devem ficar em cache mount efêmero"
fi
repo_local_count="$(grep -Fc -- '-Dmaven.repo.local=/app/.m2repo' "$backend_dockerfile")"
[[ "$repo_local_count" -eq 2 ]] || fail "go-offline e package devem compartilhar /app/.m2repo"
assert_file_contains "$backend_dockerfile" "for delay in 0 30 60 120 240"
assert_file_contains "$backend_dockerfile" "mvn -B -ntp -Dmaven.repo.local=/app/.m2repo dependency:go-offline"
assert_file_contains "$backend_dockerfile" "mvn -B -ntp -Dmaven.repo.local=/app/.m2repo package -DskipTests"
if grep -Fq 'mvn -B -U' "$backend_dockerfile"; then fail "backend não deve usar Maven -U"; fi

if compgen -G "${project_dir}/.github/workflows/*codeql*.yml" >/dev/null; then
  fail "workflow CodeQL avançado concorreria com o Default Setup"
fi
assert_file_contains "$trivy_ignore" "vulnerabilities: []"
assert_file_contains "$codeowners" "/.github/ @KauanneC"
assert_file_contains "$codeowners" "/backend/ @Ismaylla @KauanneC"
assert_file_contains "$codeowners" "/frontend/ @imsamille @KauanneC"
assert_file_contains "$contributing" "Prefira **Squash and merge**"
assert_file_contains "$contributing" "force-push e exclusão da"

echo "Workflows independentes, badges e salvaguardas de CI/CD validados."
