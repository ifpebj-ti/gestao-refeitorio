#!/usr/bin/env bash
set -Eeuo pipefail

readonly project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

cd "$project_dir/backend"
mvn -B --no-transfer-progress \
  -Dtest=MigrationLocaisArmazenamentoV29Test,LocalArmazenamentoControllerIntegrationTest,SaidaConcorrenteIntegrationTest,MovimentacaoControllerIntegrationTest,NotaDocumentoIntegrationTest,NotaControllerIntegrationTest \
  test

echo "Suíte #441 concluída; a massa ficou isolada em PostgreSQL descartável/transactions de teste."
