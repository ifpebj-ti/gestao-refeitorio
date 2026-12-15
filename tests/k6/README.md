# Testes de carga com k6

Scripts dos testes de carga do backend (#567), com execução controlada, monitoramento e relatório da #566.
Os resultados e a análise estão em
[docs/TESTES_CARGA.md](../../docs/TESTES_CARGA.md).

| Script | O que mede |
|---|---|
| `login.js` | Login local com e-mail e senha (`POST /api/auth/local`), a cada iteração. |
| `leitura.js` | Catálogo (`GET /api/produtos`), histórico (`GET /api/movimentacoes`) e relatório do mês (`GET /api/relatorios/mensal`). |
| `escrita.js` | Entrada (`POST /api/movimentacoes/entrada`) e saída menor (`POST /api/movimentacoes/saida`) no mesmo produto e local. |

Cenários, escolhidos por `K6_CENARIO`:

| Cenário | Usuários virtuais | Duração |
|---|---|---|
| `smoke` | 1 | 30 s |
| `carga` | sobe até 20 em 1 min e fica 5 min | cerca de 6,5 min |
| `pico` | sobe até 60 em 30 s e fica 1 min | 2 min |

Limites de aprovação: p95 abaixo de 500 ms, erro HTTP abaixo de 1% e mais de 99% dos `check` passando.
No `pico`, os limites são só referência.

## Só em ambiente local

Nunca rode estes testes contra produção. O `docker-compose.k6.yml` desliga o limite de requisições por usuário e
o alerta de leitura anômala, e o `usuarios-carga.sql` cria 60 contas com uma senha conhecida. Os dois existem
só para o banco e o backend locais.

## Como rodar

### Execução automatizada (recomendada)

Com o Docker aberto e o `.env` preenchido, execute na raiz:

```bash
bash scripts/run-k6-load-tests.sh smoke
```

Troque `smoke` por `carga`, `pico` ou `full`. O comando cria um ambiente Docker isolado, aplica os usuários de
carga, executa os três fluxos, coleta CPU e memória do backend e do PostgreSQL a cada 2 segundos e gera
`relatorio.md`, `recursos.csv`, os resumos JSON e os logs em `tests/k6/resultados/execucao-<data>`.

O ambiente é removido ao final. Use `KEEP_K6_ENV=true` somente para diagnóstico local.

No GitHub, o workflow manual **Load Test / k6** executa o mesmo processo em um runner efêmero e publica as
evidências por 30 dias. Ele não possui gatilho de `push`, PR ou agendamento para evitar carga acidental.

### Execução manual de um script

Na raiz do repositório, com o Docker aberto e o `.env` preenchido (`DB_PASSWORD` e `JWT_SECRET`):

1. Suba o banco e o backend com o overlay, num projeto separado do seu ambiente de dev:
   ```bash
   docker compose -p gestao-k6 -f docker-compose.yml -f docker-compose.k6.yml up -d --build db backend
   ```
   Espere `curl http://localhost:8080/actuator/health` responder `{"status":"UP"}`.
2. Crie os usuários de carga:
   ```bash
   docker compose -p gestao-k6 exec -T db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < tests/k6/usuarios-carga.sql
   ```
3. Rode um script, com o k6 em container. No PowerShell, troque `$(pwd)` por `${PWD}`:
   ```bash
   docker run --rm -v "$(pwd)/tests/k6:/scripts" -e K6_CENARIO=smoke grafana/k6:2.4.0@sha256:d41bb79cd8de5a7ad619b53570e3712633e8bff0937010a5c6c57a4747e7a276 run /scripts/leitura.js
   ```
   O resumo aparece no terminal, e o JSON completo fica em `tests/k6/resultados/<script>-<cenario>.json`,
   que não é versionado.
4. Ao terminar, apague o ambiente, com os dados:
   ```bash
   docker compose -p gestao-k6 -f docker-compose.yml -f docker-compose.k6.yml down -v
   ```

`BASE_URL` muda o endereço do backend (padrão `http://host.docker.internal:8080`).

Se a porta 8080 já estiver em uso na sua máquina, publique o backend em outra porta com `K6_BACKEND_PORT` e passe a
mesma porta no `BASE_URL`:

```bash
K6_BACKEND_PORT=18080 docker compose -p gestao-k6 -f docker-compose.yml -f docker-compose.k6.yml up -d --build db backend
docker run --rm -v "$(pwd)/tests/k6:/scripts" -e K6_CENARIO=smoke -e BASE_URL=http://host.docker.internal:18080 grafana/k6:2.4.0@sha256:d41bb79cd8de5a7ad619b53570e3712633e8bff0937010a5c6c57a4747e7a276 run /scripts/leitura.js
```

No PowerShell, defina a porta antes com `$env:K6_BACKEND_PORT = "18080"`.
