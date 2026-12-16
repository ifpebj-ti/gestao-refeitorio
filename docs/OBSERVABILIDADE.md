# Observabilidade com OpenTelemetry e LGTM

Os logs de produção também são preservados fora da VM por 90 dias. Consulte
[Logs externos no OCI Object Storage](LOGS_EXTERNOS_OCI.md) para instalação,
retenção, validação e recuperação de falhas.

O backend envia **traces** para o Tempo, **métricas** para o Mimir e **logs** para o Loki da stack LGTM,
implantada em uma VM dedicada à observabilidade na OCI.

A aplicação e a stack de observabilidade estão hospedadas em VMs distintas e se comunicam através da
rede privada da infraestrutura OCI. 

Quem faz isso é o
[agente Java do OpenTelemetry](https://github.com/open-telemetry/opentelemetry-java-instrumentation),
que vem dentro da imagem do backend e instrumenta sozinho o Spring MVC, o JDBC/Hibernate, a JVM e o
Logback. Nenhuma classe Java foi alterada: os logs SLF4J que já existem (login negado, 403, saldo
bloqueado etc.) chegam ao Loki com o `trace_id` da requisição.

## Desligado por padrão

O jar fica em `/app/opentelemetry-javaagent.jar`, mas a JVM só o carrega quando a variável
`JAVA_TOOL_OPTIONS` manda. Sem ela, a imagem roda exatamente como antes, em qualquer ambiente.

## Como ligar no servidor

1. Acrescente ao `/opt/gestao-refeitorio/.env`:
   ```
   JAVA_TOOL_OPTIONS=-javaagent:/app/opentelemetry-javaagent.jar
   OTEL_SERVICE_NAME=gestao-refeitorio
   OTEL_RESOURCE_ATTRIBUTES=service.namespace=gestao-refeitorio,deployment.environment.name=producao
   OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
   OTEL_TRACES_EXPORTER=otlp
   OTEL_METRICS_EXPORTER=otlp
   OTEL_LOGS_EXPORTER=otlp
   OTEL_EXPORTER_OTLP_TRACES_ENDPOINT=http://10.0.0.244:4318/v1/traces
   OTEL_EXPORTER_OTLP_METRICS_ENDPOINT=http://10.0.0.244:9009/otlp/v1/metrics
   OTEL_EXPORTER_OTLP_LOGS_ENDPOINT=http://10.0.0.244:3100/otlp/v1/logs
   ```
   Os endpoints utilizam o endereço privado da VM de observabilidade. As portas de ingestão do Loki, Tempo e Mimir são vinculadas somente à interface privada da VM e não ficam expostas em todas as interfaces do servidor.

   `OTEL_SERVICE_NAME` e `OTEL_RESOURCE_ATTRIBUTES` identificam o sistema e o ambiente em todos os dados enviados.

2. Rode o próximo deploy, ou recrie só o backend:
   ```bash
   cd /opt/gestao-refeitorio
   docker compose -f docker-compose.yml -f docker-compose.prod.yml -f docker-compose.observabilidade.yml up -d backend
   ```
3. Confira no log do backend a linha `opentelemetry-javaagent - version: ...` e, no Grafana, o serviço
   `gestao-refeitorio` no Tempo, no Loki e no Mimir.

Para **desligar**, remova `JAVA_TOOL_OPTIONS` do `.env` e recrie o backend.

As variáveis ficam no `.env` da VM da aplicação, que o deploy não sobrescreve. Os endpoints OTLP permanecem configurados para o endereço privado da VM de observabilidade, permitindo que o envio de telemetria continue após reinicializações e novos deploys sem necessidade de reconfiguração manual. Por isso o envio continua depois de reinicializações e de novos deploys, sem nenhum passo manual.

## Validar o envio no Grafana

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
   http_server_request_duration_count
   jvm_memory_used
   ```
   O `job` junta o namespace e o nome do serviço (`gestao-refeitorio/gestao-refeitorio`).
4. **Correlação entre log e trace:** copie o `trace_id` de uma linha do Loki e busque o trace no Tempo
   pelo ID. O trace precisa ser o da mesma requisição. Para virar um clique (botão do log para o trace e
   "Logs for this span" no Tempo), configure no Grafana o *derived field* `trace_id` na fonte Loki e o
   *trace to logs* na fonte Tempo. Essa configuração é da stack LGTM, não do backend.

## Grafana em Produção

O Grafana está implantado na VM dedicada à observabilidade e é utilizado como interface de consulta da stack LGTM.

O acesso exige autenticação e é realizado por contas individuais, sem compartilhamento de credenciais.

No Grafana estão configuradas as seguintes fontes de dados:

- Loki para logs;
- Tempo para traces;
- Mimir para métricas.

A correlação entre logs e traces permite a navegação direta Loki → Tempo e Tempo → Loki por meio do `trace_id`.

A política de retenção atualmente definida é de 30 dias para Loki, Tempo e Mimir.

As portas de ingestão da stack são restritas à interface privada da VM de observabilidade e não são publicadas em todas as interfaces do servidor.

## Segurança e operação

- **Dados pessoais:** os e-mails aparecem nos logs só mascarados, como `m***@ifpe.edu.br` (#509), com a
  primeira letra e o domínio. Para saber quem fez cada ação, use a trilha de auditoria, que guarda o ID.
  Logs gravados antes da #509 ainda podem ter o e-mail completo. O Grafana precisa ter acesso restrito e
  retenção definida. Token, `id_token` e senha nunca são registrados.
- **Rede:** as portas de ingestão do LGTM (`4318`, `9009` e `3100`) são publicadas apenas na interface
  privada da VM de observabilidade. Elas não ficam vinculadas a `0.0.0.0` ou `[::]`. O Grafana acessa
  Loki, Tempo e Mimir internamente pela rede Docker da stack.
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

Na triagem, use o `correlation_id` para conferir trace, identidade, origem, rota e resultado; revogue a
sessão se o abuso for confirmado e preserve as evidências. Escalone `CRITICAL` ao responsável de
segurança e à gestão do sistema.

A retenção operacional da stack LGTM é de 30 dias. Quando uma evidência de segurança precisar ser
preservada por período superior, ela deve ser exportada para o mecanismo de retenção externa definido
pelo projeto, conforme a política aplicável.

O teste `MonitoramentoLeituraServiceImplTest` simula enumeração em massa e comprova a emissão dos dois
alertas sem registrar o identificador original.
