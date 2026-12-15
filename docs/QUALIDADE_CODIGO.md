# Evidência do GitHub Code Quality (#597)

## Resultado atual

Snapshot consultado em **15/12/2026**, sobre a branch padrão `main` no commit
`eee6ca4b1181652a8ccc879d8ac96046afa0a5b0`:

| Métrica | Nota | Error | Warning | Note | Achados abertos |
| --- | --- | ---: | ---: | ---: | ---: |
| Maintainability | **Excellent** | 0 | 0 | 0 | 0 |
| Reliability | **Excellent** | 0 | 0 | 0 | 0 |

A consulta autenticada ao endpoint oficial
`GET /repos/ifpebj-ti/gestao-refeitorio/code-quality/findings?state=open`
retornou **zero achados abertos**. Segundo a
[referência de métricas e notas do GitHub](https://docs.github.com/en/code-security/reference/code-quality/metrics-and-ratings),
uma categoria sem achados recebe a nota `Excellent`.

Os resultados interativos ficam em **Security and quality → Code quality →
Standard findings**. O acesso depende das permissões do usuário no GitHub.

## Como reproduzir

Use um token somente leitura com a permissão de repositório
`Code quality: read`. O token é lido da variável de ambiente e nunca é gravado
no relatório:

```bash
GH_TOKEN="..." node scripts/code-quality-report.mjs \
  --repository ifpebj-ti/gestao-refeitorio \
  --commit "$(git rev-parse origin/main)" > code-quality-report.md
```

O script pagina todos os achados abertos e calcula cada nota pela maior
severidade encontrada:

| Maior severidade aberta | Nota resultante |
| --- | --- |
| nenhuma | Excellent |
| Note | Good |
| Warning | Fair |
| Error | Poor |

## Limitação de acesso público

O GitHub não oferece um badge público oficial para Maintainability ou
Reliability. Em 15/12/2026, a API oficial respondeu `403` sem autenticação; a
documentação do endpoint exige a permissão `Code quality: read`. Por isso, os
badges do README apontam para este snapshot versionado e não devem ser
interpretados como consulta em tempo real.

Para atualizar a evidência, uma pessoa autorizada deve gerar o relatório
novamente, revisar o resultado e atualizar este arquivo no mesmo PR. Esse
procedimento publica somente totais agregados e a nota, sem expor achados,
credenciais ou configurações administrativas.

## Referências

- [GitHub — Metrics and scores reference](https://docs.github.com/en/code-security/reference/code-quality/metrics-and-ratings)
- [GitHub — REST API endpoints for code quality](https://docs.github.com/en/rest/code-quality/code-quality)
- [GitHub — Interpreting Code Quality results](https://docs.github.com/en/code-security/how-tos/maintain-quality-code)
