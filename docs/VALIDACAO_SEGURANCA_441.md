# Evidências reproduzíveis da issue #441

`scripts/tests/security-regression-suite.sh` executa, em PostgreSQL descartável, a restauração idempotente
dos locais de armazenamento, o endpoint dinâmico, corridas de saldo, IDOR de fotos, autorização das
movimentações e ownership/RBAC de notas e documentos. Os testes usam transações ou containers
descartáveis e não deixam massa residual.

Execute com Java 21 e Docker ativos. Preserve `backend/target/surefire-reports` como evidência. Falhas
confirmadas devem ser registradas em issue separada com severidade, cenário, resultado esperado e real,
sem anexar tokens, documentos ou dados pessoais. A CI já roda a suíte completa em todo PR; o script serve
para a reexecução focada e auditável após a restauração dos locais.
