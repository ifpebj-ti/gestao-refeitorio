# Logs externos no OCI Object Storage

Esta configuração atende à issue #236 enviando, a cada cinco minutos, os logs do
Nginx, dos containers da aplicação e do journal da VM para um bucket privado fora
da máquina. O destino usa retenção temporal de 90 dias; uma política de ciclo de
vida remove os objetos no 91º dia.

## O que é coletado

| Arquivo no pacote | Origem |
| --- | --- |
| `nginx-access-error.log` | `stdout` (acesso) e `stderr` (erro) do proxy Nginx |
| `backend.log` | container do backend |
| `frontend.log` | container do frontend |
| `postgres.log` | container do PostgreSQL |
| `vm-journal.log` | systemd journal da VM |
| `intervalo.txt` | início/fim UTC, host e retenção esperada |

Os pacotes são compactados, recebem um arquivo SHA-256 e usam o caminho
`logs/producao/<host>/AAAA/MM/DD/`. O cursor só avança após os dois uploads
terminarem, evitando perder um intervalo quando a OCI estiver indisponível.

O driver `local` do Docker também está limitado a cinco arquivos de 10 MiB por
container. Essa rotação controla o disco da VM; a cópia no Object Storage é a
fonte protegida contra exclusão local.

## 1. Criar e proteger o bucket

Crie um bucket **privado**, exclusivo para produção, no mesmo compartment da VM.
O Object Storage cifra os objetos em repouso; uma chave do OCI Vault pode ser
selecionada caso a política institucional exija chave gerenciada pelo cliente.

Instale a [OCI CLI](https://docs.oracle.com/en-us/iaas/Content/API/SDKDocs/cliinstall.htm)
na VM antes de habilitar o timer. O instalador verifica `oci`, `docker` e
`systemctl` e não ativa o serviço se algum desses comandos estiver ausente.

Crie uma regra temporal ativa de 90 dias:

```bash
oci os retention-rule create \
  --bucket-name gestao-refeitorio-logs-prod \
  --display-name preservar-logs-90-dias \
  --time-amount 90 \
  --time-unit DAYS
```

A regra impede alteração e exclusão de cada objeto por 90 dias. Valide-a antes de
solicitar o bloqueio permanente: a OCI exige uma espera de 14 dias e, depois de
bloqueada, a duração só pode aumentar.

Configure a expiração após o período mínimo:

```bash
oci os object-lifecycle-policy put \
  --bucket-name gestao-refeitorio-logs-prod \
  --items file:///opt/gestao-refeitorio/oci/log-lifecycle-policy.json
```

Esse comando substitui a política de lifecycle completa do bucket. Use um
bucket exclusivo para os logs ou incorpore outras regras existentes ao JSON
antes da execução.

Confira as duas políticas:

```bash
oci os retention-rule list --bucket-name gestao-refeitorio-logs-prod
oci os object-lifecycle-policy get --bucket-name gestao-refeitorio-logs-prod
```

O arquivo de lifecycle usa os campos JSON oficiais `isEnabled`, `timeAmount`,
`timeUnit` e `objectNameFilter`. O teste de infraestrutura rejeita alterações
que removam o prefixo `logs/producao/` ou reduzam o prazo para menos de 90 dias.

## 2. Autorizar a VM sem credenciais estáticas

Inclua somente a VM de produção em um dynamic group e conceda acesso ao bucket.
Exemplo de políticas (substitua nomes e compartment):

```text
Allow dynamic-group gestao-refeitorio-producao to read buckets in compartment producao where target.bucket.name='gestao-refeitorio-logs-prod'
Allow dynamic-group gestao-refeitorio-producao to manage objects in compartment producao where target.bucket.name='gestao-refeitorio-logs-prod'
```

A retenção temporal continua impedindo overwrite/delete durante os 90 dias mesmo
que a VM seja comprometida. O script usa `--auth instance_principal`, portanto
nenhuma API key, fingerprint ou chave privada fica no servidor.

Teste a identidade na VM:

```bash
oci os ns get --auth instance_principal
```

## 3. Instalar o timer na VM

O workflow de CD envia o exportador e as unidades systemd para
`/opt/gestao-refeitorio`. Na primeira instalação:

```bash
sudo bash /opt/gestao-refeitorio/configure-log-export.sh
sudoedit /etc/gestao-refeitorio/log-export.env
sudo bash /opt/gestao-refeitorio/configure-log-export.sh
```

Na primeira chamada, o instalador cria o arquivo de configuração com permissão
`0600` e para antes de ativar o serviço. Preencha pelo menos:

```dotenv
OCI_LOG_BUCKET=gestao-refeitorio-logs-prod
OCI_LOG_PREFIX=logs/producao
OCI_LOG_RETENTION_DAYS=90
```

Depois disso, o CD atualiza o exportador automaticamente. A unidade executa como
root porque precisa ler o journal e o socket do Docker.

## 4. Validar a coleta e a visualização externa

Force uma execução e confira o estado local:

```bash
sudo systemctl start gestao-log-export.service
sudo systemctl status gestao-log-export.service --no-pager
sudo journalctl -u gestao-log-export.service --since "15 minutes ago"
sudo cat /var/lib/gestao-refeitorio-log-export/cursor.utc
```

No painel OCI, abra **Storage > Object Storage & Archive Storage > Buckets**,
selecione o bucket e navegue em `logs/producao/<host>/`. Devem existir um
`.tar.gz` e seu `.sha256` para cada intervalo.

Também é possível validar por CLI, a partir de uma estação administrativa:

```bash
oci os object list \
  --bucket-name gestao-refeitorio-logs-prod \
  --prefix logs/producao/ \
  --query 'data[].name'

oci os object get \
  --bucket-name gestao-refeitorio-logs-prod \
  --name '<nome-retornado>.tar.gz' \
  --file /tmp/logs-producao.tar.gz

tar -tzf /tmp/logs-producao.tar.gz
```

Abra os arquivos do pacote e confirme eventos recentes do Nginx e da aplicação.
Registre na issue uma captura da listagem externa, do conteúdo do pacote e das
regras de retenção/ciclo de vida, ocultando OCIDs e outros identificadores.

## Operação e diagnóstico

- Frequência: cinco minutos, com até 30 segundos de atraso aleatório.
- Retenção protegida: 90 dias por objeto; expiração operacional no 91º dia.
- Se o upload falhar, o cursor permanece no último intervalo confirmado e a
  próxima execução tenta novamente.
- Se um container obrigatório estiver parado, a rodada falha sem avançar o
  cursor; investigue com `journalctl -u gestao-log-export.service`.
- Monitore falhas consecutivas do serviço no sistema de alertas da VM.
