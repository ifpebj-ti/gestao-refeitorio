# Observabilidade com OpenTelemetry e LGTM

Os logs de produção também são preservados fora da VM por 90 dias. Consulte
[Logs externos no OCI Object Storage](LOGS_EXTERNOS_OCI.md) para instalação,
retenção, validação e recuperação de falhas.

O backend pode enviar **traces** para o Tempo, **métricas** para o Mimir e **logs** para o Loki do
LGTM que roda na VM da OCI (compose separado, rede Docker `lgtm_default`) (#314). Quem faz isso é o
[agente Java do OpenTelemetry](https://github.com/open-telemetry/opentelemetry-java-instrumentation),
que vem dentro da imagem do backend e instrumenta sozinho o Spring MVC, o JDBC/Hibernate, a JVM e o
Logback. Nenhuma classe Java foi alterada: os logs SLF4J que já existem (login negado, 403, saldo
bloqueado etc.) chegam ao Loki com o `trace_id` da requisição.

## Desligado por padrão

O jar fica em `/app/opentelemetry-javaagent.jar`, mas a JVM só o carrega quando a variável
`JAVA_TOOL_OPTIONS` manda. Sem ela, a imagem roda exatamente como antes, em qualquer ambiente.

## Como ligar no servidor

1. Confirme que a rede do LGTM existe: `docker network inspect lgtm_default`.
2. Acrescente ao `/opt/gestao-refeitorio/.env`:
   ```
   JAVA_TOOL_OPTIONS=-javaagent:/app/opentelemetry-javaagent.jar
   OTEL_SERVICE_NAME=gestao-refeitorio
   OTEL_RESOURCE_ATTRIBUTES=service.namespace=gestao-refeitorio,deployment.environment.name=producao
   OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
   OTEL_TRACES_EXPORTER=otlp
   OTEL_METRICS_EXPORTER=otlp
   OTEL_LOGS_EXPORTER=otlp
   OTEL_EXPORTER_OTLP_TRACES_ENDPOINT=http://lgtm-tempo-1:4318/v1/traces
   OTEL_EXPORTER_OTLP_METRICS_ENDPOINT=http://lgtm-mimir-1:9009/otlp/v1/metrics
   OTEL_EXPORTER_OTLP_LOGS_ENDPOINT=http://lgtm-loki-1:3100/otlp/v1/logs
   ```
   Os endereços usam o nome dos containers do LGTM: dentro do container do backend, `localhost` é o
   próprio backend. `OTEL_SERVICE_NAME` e `OTEL_RESOURCE_ATTRIBUTES` identificam o sistema e o ambiente
   em todos os dados enviados (#548): use `deployment.environment.name=homologacao` se um dia houver
   outro ambiente mandando para o mesmo LGTM. As variáveis chegam ao container pelo `env_file`; não repasse no `environment`
   do compose.
3. Rode o próximo deploy, ou recrie só o backend:
   ```bash
   cd /opt/gestao-refeitorio
   docker compose -f docker-compose.yml -f docker-compose.prod.yml -f docker-compose.observabilidade.yml up -d backend
   ```
4. Confira no log do backend a linha `opentelemetry-javaagent - version: ...` e, no Grafana, o serviço
   `gestao-refeitorio` no Tempo, no Loki e no Mimir.

Para **desligar**, remova `JAVA_TOOL_OPTIONS` do `.env` e recrie o backend.

As variáveis ficam no `.env` do servidor, que o deploy não sobrescreve, e o `scripts/deploy-remote.sh`
reaplica o overlay da rede `lgtm_default` em todo deploy e rollback. Por isso o envio continua depois de
reinicializações e de novos deploys, sem nenhum passo manual.

## Validar o envio no Grafana (#548)

Depois de ligar, use o sistema por alguns minutos (login, listagem de produtos, uma movimentação) e confira
no Grafana, em **Explore**. Guarde um print de cada item como evidência.

1. **Logs (Loki):**
   ```logql
   {service_name="gestao-refeitorio"}
   ```
   Devem aparecer as linhas do backend, como `Login realizado com sucesso: m***@ifpe.edu.br`, com o
   e-mail mascarado. Abra uma linha: os campos `trace_id` e `span_id` vêm preenchidos.
2. **Traces (Tempo):**
   ```traceql
   {resource.service.name="gestao-refeitorio" && span.http.route="/api/produtos"}
   ```
   Cada requisição vira um trace com o span HTTP e os spans das consultas SQL.
3. **Métricas (Mimir):**
   ```promql
   sum by (http_route) (rate(http_server_request_duration_seconds_count{job=~".*gestao-refeitorio"}[5m]))
   jvm_memory_used_bytes{job=~".*gestao-refeitorio"}
   ```
   O `job` junta o namespace e o nome do serviço (`gestao-refeitorio/gestao-refeitorio`).
4. **Correlação entre log e trace:** copie o `trace_id` de uma linha do Loki e busque o trace no Tempo
   pelo ID. O trace precisa ser o da mesma requisição. Para virar um clique (botão do log para o trace e
   "Logs for this span" no Tempo), configure no Grafana o *derived field* `trace_id` na fonte Loki e o
   *trace to logs* na fonte Tempo. Essa configuração é da stack LGTM, não do backend.

## Rede compartilhada

O `docker-compose.observabilidade.yml` coloca o backend também na rede externa `lgtm_default`. O
`scripts/deploy-remote.sh` só aplica esse overlay quando a rede existe; sem ela, o deploy segue normal,
sem observabilidade e sem rollback (o mesmo vale para o rollback do próprio script).

Se a rede for criada **depois** de um deploy, o backend só entra nela no deploy seguinte. Para
conectar na hora:

```bash
docker network connect lgtm_default gestao-refeitorio-backend-1
```

## Segurança e operação

- **Dados pessoais:** os e-mails aparecem nos logs só mascarados, como `m***@ifpe.edu.br` (#509), com a
  primeira letra e o domínio. Para saber quem fez cada ação, use a trilha de auditoria, que guarda o ID.
  Logs gravados antes da #509 ainda podem ter o e-mail completo. O Grafana precisa ter acesso restrito e
  retenção definida. Token, `id_token` e senha nunca são registrados.
- **Rede:** as portas do LGTM (4318, 9009, 3100) ficam só na rede Docker interna. O envio é HTTP sem
  TLS e sem autenticação; não exponha essas portas para fora da VM.
- **O que o agente captura:** URL, método, rota e status das requisições e as queries SQL sanitizadas
  (sem valores). Não captura cabeçalhos, porque `OTEL_INSTRUMENTATION_HTTP_SERVER_CAPTURE_REQUEST_HEADERS`
  fica vazia: o `Authorization` e o cookie `token` nunca saem do backend. Também não captura o corpo das
  requisições nem das respostas, então senha, `id_token` e dados de cadastro não são enviados. Não ligue
  a captura de cabeçalhos nem a de atributos do MDC sem rever esta lista (#548).
- **LGTM fora do ar:** a aplicação continua atendendo normalmente; o agente só tenta reenviar e
  registra avisos no log.
- **Memória:** o backend tem limite de 512M em produção e o agente acrescenta algumas dezenas de MB.
  Acompanhe com `docker stats` depois de ligar e, se for preciso, aumente o limite no
  `docker-compose.prod.yml`.

## Atualizar a versão do agente

O Dependabot não acompanha o jar baixado por URL. Para atualizar:

1. Pegue a versão e o digest da release:
   ```bash
   gh api repos/open-telemetry/opentelemetry-java-instrumentation/releases/latest \
     --jq '.tag_name, (.assets[] | select(.name=="opentelemetry-javaagent.jar") | .digest)'
   ```
2. Troque `OTEL_AGENT_VERSION` e `OTEL_AGENT_SHA256` no `backend/Dockerfile`. O build falha se o
   checksum não bater.
3. Se o Trivy apontar CVE crítica dentro do agente, essa atualização costuma ser a correção.

## Leituras anômalas e possível exfiltração (#443)

O backend mantém um baseline por identidade, origem e rota para `GET` em `/api/usuarios`,
`/api/produtos`, `/api/relatorios`, `/api/movimentacoes` e `/api/notas`. Identificadores de recurso são
reduzidos a hash; tokens, parâmetros, corpos e documentos não entram no evento. Cada resposta recebe
`X-Correlation-ID`, também presente no MDC dos logs.

O padrão inicial é 60 leituras ou 20 recursos distintos em 60 segundos. Ajuste
`MONITORAMENTO_LEITURA_LIMITE`, `MONITORAMENTO_ENUMERACAO_LIMITE` e
`MONITORAMENTO_LEITURA_JANELA_SEGUNDOS` após observar sete dias de tráfego normal. Os alertas são
`HIGH` para volume e `CRITICAL` para enumeração; o responsável padrão é `DevSecOps`, configurável por
`MONITORAMENTO_ALERTA_RESPONSAVEL`.

Consultas sugeridas no Loki:

```logql
{service_name="gestao-refeitorio"} |= "SECURITY_READ_ANOMALY"
sum by (severity, reason, route) (count_over_time({service_name="gestao-refeitorio"} |= "SECURITY_READ_ANOMALY" [5m]))
```

O painel deve exibir `security.sensitive.reads` por rota/resultado e `security.read.anomalies` por
severidade/motivo. Configure alerta imediato para `CRITICAL` e em até cinco minutos para `HIGH`.
Na triagem, use o `correlation_id` para conferir trace, identidade, origem, rota e resultado; revogue a
sessão se o abuso for confirmado e preserve as evidências. Escalone `CRITICAL` ao responsável de
segurança e à gestão do sistema. Restrinja o Grafana e retenha esses eventos por 90 dias, ou pelo prazo
institucional vigente. O teste `MonitoramentoLeituraServiceImplTest` simula enumeração em massa e
comprova a emissão dos dois alertas sem registrar o identificador original.
