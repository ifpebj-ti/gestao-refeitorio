# Auditoria e limpeza de artefatos legados (#598)

## Escopo auditado

A auditoria de 14/12/2026 comparou:

- tags Git e releases do repositório;
- tags públicas dos pacotes `gestao-refeitorio-backend` e
  `gestao-refeitorio-frontend` no GHCR;
- histórico dos workflows que publicavam imagens de desenvolvimento;
- versão implantada e mecanismo de rollback do `deploy-remote.sh`.

## Artefatos classificados como legados

| Artefato | Origem | Motivo para remoção |
| --- | --- | --- |
| tag Git `0.0.1` | fluxo anterior ao Release Please | não possui GitHub Release e foi substituída pelas tags `gestao-refeitorio-vX.Y.Z` |
| tags GHCR `0.0.1` | imagens fixas do Compose antigo | não são referenciadas pelo Compose, produção ou rollback atuais |
| tag GHCR `dev` | workflow `deploy-dev.yml` removido | ambiente/workflow de desenvolvimento não existe mais |
| tags GHCR `dev-*` | workflow `deploy-dev.yml` removido | foram publicadas apenas para o fluxo antigo de desenvolvimento |

As tags `dev-*` podem compartilhar a mesma versão GHCR com um alias `sha-*`.
Quando isso ocorre, a versão inteira é removida: o alias SHA não é release nem
referência de rollback, e o commit correspondente permanece no histórico Git.

Quando uma tag `dev-*` compartilha o digest com uma tag de release, a versão é
preservada integralmente. O GHCR exclui a versão (digest) inteira, não apenas um
alias; portanto, remover a tag legada também apagaria a imagem válida da release.

## Artefatos preservados

- Todas as 34 releases e tags do Release Please, de
  `gestao-refeitorio-v0.2.0` a `gestao-refeitorio-v0.26.0`.
- Tags de imagem semânticas (`X.Y.Z`), equivalentes do Release Please,
  `latest` e imagens/assinaturas associadas a releases.
- A versão `0.26.0`, última release implantada, e as versões anteriores que
  permanecem disponíveis para rollback manual e rastreabilidade.
- `CHANGELOG.md` e `.release-please-manifest.json`, cuja versão continua
  sincronizada com a release mais recente.

## Resultado da limpeza

A execução de 15/12/2026 removeu 43 versões GHCR exclusivamente legadas e a
tag Git `0.0.1`. A evidência está no workflow
[`Legacy artifacts / branch cleanup`](https://github.com/ifpebj-ti/gestao-refeitorio/actions/runs/49451260783),
cujo relatório é mantido por 90 dias.

A verificação posterior confirmou nos dois pacotes:

- ausência das tags `0.0.1` e `dev`;
- presença de `latest`, `0.26.0` e `gestao-refeitorio-v0.26.0`;
- preservação de quatro versões compartilhadas com `0.2.0` e `0.3.0`.

Essas quatro versões ainda expõem 12 aliases `dev-*` (cinco no backend e sete
no frontend). Eles foram intencionalmente preservados porque o GHCR só permite
excluir o digest completo, o que também removeria as imagens versionadas usadas
para rastreabilidade e rollback. Não restou nenhuma versão exclusivamente
legada.

## Salvaguardas e reprodução

O script `scripts/cleanup-legacy-artifacts.sh` consulta as versões completas dos
dois pacotes antes de alterar qualquer coisa. Se uma candidata também possuir
uma tag semântica, `latest` ou `gestao-refeitorio-vX.Y.Z`, essa versão é ignorada
e registrada no relatório; somente versões exclusivamente legadas são removidas.

```bash
# Somente inventário e relatório
bash scripts/cleanup-legacy-artifacts.sh --audit

# Exclusão após revisar o relatório
bash scripts/cleanup-legacy-artifacts.sh --apply
```

O workflow `Maintenance / Legacy artifacts` usa `GITHUB_TOKEN`, gera um relatório
Markdown e o mantém como artefato por 90 dias. A tag Git `0.0.1` só é removida se
ainda apontar para o SHA histórico esperado, evitando excluir uma tag recriada.

Versões GHCR excluídas podem ser restauradas por até 30 dias, desde que o mesmo
namespace continue disponível. A tag Git pode ser recriada no SHA documentado.
