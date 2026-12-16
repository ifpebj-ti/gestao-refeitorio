# Higienização controlada de dados de testes de segurança

O fluxo da issue #440 usa uma lista positiva de UUIDs. Ele nunca descobre ou exclui registros por
nome, domínio de e-mail, data ou outro padrão amplo. A execução em produção é deliberadamente separada
em inventário, aprovação, backup e aplicação.

## 1. Inventário e classificação (somente leitura)

Copie `config/security-test-data-allowlist.example.tsv` para fora do repositório e registre somente
itens cuja origem artificial tenha evidência. As entidades aceitas são `usuarios`, `produtos`,
`remetentes`, `cardapios`, `itens_cardapio`, `notas` e `movimentacoes`. O motivo não pode conter PII.

```bash
bash scripts/security-test-data-inventory.sh /caminho/inventario.tsv \
  | tee /caminho/evidencias/inventario.txt
```

A saída contém apenas tipo, UUID, existência e quantidade de dependências. Revise cada UUID com o
responsável pelos dados e registre a aprovação (por exemplo, o comentário da issue). Preserve o SHA-256
exibido: qualquer alteração posterior na lista invalida a aprovação.

Relações mistas exigem cuidado. Uma nota e suas movimentações devem estar todas no inventário; um
produto só pode ser removido se suas movimentações e itens artificiais também estiverem aprovados; um
remetente só pode ser removido se todas as suas notas estiverem aprovadas. O script aborta se detectar
um desses vínculos com um registro não aprovado.

## 2. Backup verificável

Gere o backup antes da higienização e fora da árvore Git. O procedimento oficial produz um `sql.gz`
com permissão restrita:

```bash
sudo APP_DIR=/opt/gestao-refeitorio \
  BACKUP_DIR=/var/backups/gestao-refeitorio \
  bash scripts/backup-postgres.sh
sha256sum /var/backups/gestao-refeitorio/gestao-refeitorio-AAAAmmdd-HHMMSS.sql.gz
```

Além do checksum, a aplicação valida o gzip e a marca final emitida pelo `pg_dump`. A restauração de
teste e a política de retenção estão em `docs/BACKUP_POSTGRES.md`.

## 3. Dry-run e aplicação aprovada

O comando sem `--apply` sempre executa apenas o inventário:

```bash
bash scripts/cleanup-security-test-data.sh /caminho/inventario.tsv
```

Somente depois da aprovação, execute com os controles obrigatórios:

```bash
APPROVED_INVENTORY_SHA256='<sha256-da-lista-aprovada>' \
APPROVAL_REFERENCE='issue-440#comentario-123' \
BACKUP_FILE='/var/backups/gestao-refeitorio/gestao-refeitorio-AAAAmmdd-HHMMSS.sql.gz' \
BACKUP_SHA256='<sha256-do-backup>' \
EVIDENCE_FILE='/var/log/gestao-refeitorio/higienizacao-440.txt' \
bash scripts/cleanup-security-test-data.sh --apply /caminho/inventario.tsv
```

O diretório do arquivo de evidência deve existir e ser restrito ao operador, e o arquivo informado não
pode existir previamente. A evidência registra
checksums, referência da aprovação, contagens, resultado e horários, mas não nomes, e-mails, documentos
ou justificativas do inventário.

## Garantias e validação posterior

A aplicação obtém um lock, executa tudo em uma única transação e remove dependências na ordem correta:
documentos/vínculos de notas; notas; fotos/produção interna; movimentações; itens; cardápios; produtos;
remetentes. O saldo dos produtos afetados é recalculado. Contas são anonimizadas e desativadas para
preservar chaves históricas e a auditoria; a versão de sessão só é incrementada na primeira execução.
Uma execução repetida é segura e não altera novamente contas já anonimizadas.

As FKs são verificadas antes do commit, relações com dados fora da lista abortam toda a transação e ao
menos um administrador ativo deve permanecer. Ao final, a evidência deve mostrar zero em
`alvos_fisicos_remanescentes` e `contas_nao_anonimizadas`. Confirme também as telas de estoque,
relatórios, cardápio e autenticação. Se qualquer validação falhar, preserve a evidência, interrompa o
fluxo e restaure o backup conforme `docs/BACKUP_POSTGRES.md`.

Nenhuma exclusão em produção faz parte do merge deste código.
