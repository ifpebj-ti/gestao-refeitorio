#!/usr/bin/env bash
set -Eeuo pipefail

readonly overlay="${1:-docker-compose.prod.yml}"
compose=(docker compose -f docker-compose.yml -f "$overlay")

for variable in DB_NAME DB_USER DB_MIGRATION_USER DB_MIGRATION_PASSWORD DB_RUNTIME_USER DB_RUNTIME_PASSWORD; do
  if [[ -z "${!variable:-}" ]]; then
    echo "Variável obrigatória ausente: $variable" >&2
    exit 1
  fi
done

if [[ "$DB_USER" == "$DB_MIGRATION_USER" || "$DB_USER" == "$DB_RUNTIME_USER" || "$DB_MIGRATION_USER" == "$DB_RUNTIME_USER" ]]; then
  echo "As identidades administrativa, migration e runtime devem ser diferentes." >&2
  exit 1
fi

# psql não permite parametrizar identificadores em ALTER ROLE; o bloco valida o formato antes de interpolar.
if [[ ! "$DB_MIGRATION_USER" =~ ^[a-z_][a-z0-9_]*$ || ! "$DB_RUNTIME_USER" =~ ^[a-z_][a-z0-9_]*$ ]]; then
  echo "Nomes de roles inválidos; use somente letras minúsculas, números e underscore." >&2
  exit 1
fi

"${compose[@]}" exec -T db sh -ceu "
psql -v ON_ERROR_STOP=1 --username \"\$POSTGRES_USER\" --dbname \"\$POSTGRES_DB\" \\
  -v db_name=\"\$POSTGRES_DB\" \\
  -v migration_password=\"\$DB_MIGRATION_PASSWORD\" -v runtime_password=\"\$DB_RUNTIME_PASSWORD\" <<'SQL'
DO \$\$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${DB_MIGRATION_USER}') THEN
    CREATE ROLE ${DB_MIGRATION_USER} LOGIN;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${DB_RUNTIME_USER}') THEN
    CREATE ROLE ${DB_RUNTIME_USER} LOGIN;
  END IF;
END
\$\$;
ALTER ROLE ${DB_MIGRATION_USER} PASSWORD :'migration_password';
ALTER ROLE ${DB_RUNTIME_USER} PASSWORD :'runtime_password';
ALTER SCHEMA public OWNER TO ${DB_MIGRATION_USER};
DO \$ownership\$
DECLARE objeto record;
BEGIN
  FOR objeto IN
    SELECT c.relkind, n.nspname, c.relname
      FROM pg_class c
      JOIN pg_namespace n ON n.oid = c.relnamespace
     WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p', 'S', 'v', 'm')
  LOOP
    EXECUTE format(
      'ALTER %s %I.%I OWNER TO %I',
      CASE objeto.relkind WHEN 'S' THEN 'SEQUENCE' WHEN 'v' THEN 'VIEW'
        WHEN 'm' THEN 'MATERIALIZED VIEW' ELSE 'TABLE' END,
      objeto.nspname, objeto.relname, '${DB_MIGRATION_USER}'
    );
  END LOOP;
END
\$ownership\$;
REVOKE CREATE ON SCHEMA public FROM PUBLIC, ${DB_RUNTIME_USER};
GRANT CONNECT ON DATABASE :\"db_name\" TO ${DB_MIGRATION_USER}, ${DB_RUNTIME_USER};
GRANT USAGE ON SCHEMA public TO ${DB_RUNTIME_USER};
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO ${DB_RUNTIME_USER};
GRANT USAGE, SELECT, UPDATE ON ALL SEQUENCES IN SCHEMA public TO ${DB_RUNTIME_USER};
ALTER DEFAULT PRIVILEGES FOR ROLE ${DB_MIGRATION_USER} IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ${DB_RUNTIME_USER};
ALTER DEFAULT PRIVILEGES FOR ROLE ${DB_MIGRATION_USER} IN SCHEMA public
  GRANT USAGE, SELECT, UPDATE ON SEQUENCES TO ${DB_RUNTIME_USER};
SQL
"

echo "Roles PostgreSQL configuradas; nenhuma credencial foi exibida."
