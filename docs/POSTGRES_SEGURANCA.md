# PostgreSQL: menor privilégio e TLS

Produção usa três identidades distintas: `DB_USER` administra o container, `DB_MIGRATION_USER` possui o
schema e executa Flyway, e `DB_RUNTIME_USER` recebe somente DML. As senhas ficam no `.env` protegido do
servidor/secrets do deploy e nunca no repositório ou logs. O profile `prod` não possui fallback para as
duas credenciais da aplicação e usa `sslmode=require` por padrão.

## Implantação sem indisponibilidade

1. Gere certificado e chave para o nome DNS interno `db` com a PKI institucional. Instale-os como
   `/opt/gestao-refeitorio/postgres-tls/server.crt` e `server.key`; não versione a chave. Para validação
   completa da CA, monte também a CA no backend e migre `DB_SSLMODE` de `require` para `verify-full`.
2. Faça backup verificável. Preencha no `.env` senhas diferentes para admin, migration e runtime.
3. Recrie somente o banco com o overlay de produção e confirme `SELECT ssl FROM pg_stat_ssl WHERE pid=pg_backend_pid()`.
4. Exporte as variáveis do `.env` no shell administrativo e execute
   `scripts/configure-postgres-roles.sh docker-compose.prod.yml`. O script é idempotente, transfere o
   ownership dos objetos do schema para migration e aplica grants de runtime.
5. Teste explicitamente a negação: conecte como runtime e tente `CREATE TABLE ddl_deve_falhar(id int)`.
   Teste `SELECT/INSERT/UPDATE/DELETE` e rode as migrations como migration.
6. Faça o deploy. O preflight Flyway conecta com a identidade de migration e TLS antes da troca dos
   containers. Em falha, os containers da aplicação permanecem intactos.

Rotacione uma credencial por vez: altere a senha da role, atualize o secret e recrie o backend; preserve
a credencial anterior até o health check. Em recuperação, restaure o backup como admin, reaplique o
script de roles e valide Flyway antes de liberar tráfego. Nunca use `flyway repair` sem registrar e
aprovar a causa do checksum divergente.
