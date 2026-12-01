# Higienização controlada de dados de testes de segurança

O fluxo da issue #440 usa uma lista positiva de UUIDs; não procura nem exclui registros por nome,
domínio de e-mail ou padrão amplo. Copie `config/security-test-data-allowlist.example.tsv`, levante as
evidências e obtenha aprovação humana da lista antes de qualquer alteração.

1. Execute `scripts/security-test-data-inventory.sh lista-aprovacao.tsv` e preserve a saída. Ela contém
   somente entidade, UUID, existência e quantidade de dependências, sem nome, e-mail ou documento.
2. Revise cada item com o responsável pelos dados. Gere um backup por `scripts/backup-postgres.sh` e
   calcule `sha256sum` do backup e da lista aprovada.
3. Reexecute sem `--apply` para confirmar o dry-run.
4. Somente após a aprovação, defina `APPROVED_INVENTORY_SHA256`, `BACKUP_FILE` e `BACKUP_SHA256` e rode
   `scripts/cleanup-security-test-data.sh --apply lista-aprovacao.tsv`.

A execução é transacional e idempotente. Cardápios e seus itens artificiais são removidos; produtos só
são removidos se não possuírem movimentações; remetentes e contas são anonimizados/inativados para
preservar referências históricas. Qualquer divergência de inventário, backup ou dependência aborta a
transação. Depois, valide integridade, relatórios e autenticação e anexe as saídas sem PII à issue.

Nenhuma exclusão em produção faz parte do merge: a etapa `--apply` exige aprovação e evidência externas.
