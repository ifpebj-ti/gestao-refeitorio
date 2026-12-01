#!/usr/bin/env sh
set -eu

cert_source=/run/postgres-tls/server.crt
key_source=/run/postgres-tls/server.key
tls_dir=/var/lib/postgresql/tls

if [ ! -s "$cert_source" ] || [ ! -s "$key_source" ]; then
  echo "Certificado TLS do PostgreSQL ausente em /run/postgres-tls." >&2
  exit 1
fi

install -d -m 0700 -o postgres -g postgres "$tls_dir"
install -m 0644 -o postgres -g postgres "$cert_source" "$tls_dir/server.crt"
install -m 0600 -o postgres -g postgres "$key_source" "$tls_dir/server.key"

exec docker-entrypoint.sh "$@"
