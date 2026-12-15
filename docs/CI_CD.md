# Estratégia de CI/CD

## Diagnóstico da base

O repositório é um monorepo com frontend Next.js 16/TypeScript, API Spring Boot 4/Java 21,
PostgreSQL 16 e migrações Flyway. O backend possui testes JUnit unitários e de integração,
incluindo Testcontainers, Flyway e autorização por perfil. O frontend possui testes automatizados
com Vitest, React Testing Library e jsdom para autenticação, componentes, utilitários e fluxos de
usuários.

Os dois lados da aplicação possuem gate de cobertura de 70%. No frontend, o Vitest exige o mínimo
para linhas, statements e funções; no backend, o JaCoCo exige 70% de linhas. Os relatórios HTML e
LCOV do frontend e os relatórios JaCoCo/Surefire do backend são publicados como artefatos da
execução por 14 dias.

Antes desta revisão, as automações tinham cinco problemas bloqueantes:

- `npm ci` era executado enquanto `frontend/package-lock.json` estava ignorado;
- o CI chamava `npm test`, mas esse script não existe;
- o backend Maven estava configurado como npm no Dependabot;
- a versão dependia da criação manual de tags e havia dois workflows publicando as mesmas imagens;
- o deploy de produção usava a tag fixa `0.0.1` e havia sobreposição entre fluxos de publicação.

## Fluxo proposto

```text
feat/* | feature/* | fix/* | chore/*
             |
             v
pull request -> CI + Security -> checks obrigatórios -> main
                                                    |
                                                    v
                              CI publica badges de cobertura
                                                    |
                                                    v
                      Security publica imagens sha-<commit> assinadas
                                                    |
                                                    v
                                      dispara CD / Release
                         |
                         v
                  Release Please
                         |
                         v
                    PR de release
                         |
                         v
        tag vX.Y.Z + GitHub Release + imagens X.Y.Z
                         |
                         v
              environment production -> deploy
```

O artefato implantado sempre é identificado por uma tag imutável (`sha-<commit>` durante a
validação e `X.Y.Z` na release). A tag móvel `latest` existe apenas para conveniência e não é usada
como referência de rollback pelo script de deploy.

## Versionamento automático

O `release-please` lê Conventional Commits em `main`, mantém um PR de release com changelog e
calcula SemVer sem alterar arquivos do frontend ou backend:

- `fix:` gera PATCH;
- `feat:` gera MINOR;
- `feat!:` ou `BREAKING CHANGE:` gera MAJOR;
- `chore:`, `docs:`, `test:` e `ci:` entram no histórico, mas não elevam a versão sozinhos.

Ao mesclar o PR de release, a automação cria `vX.Y.Z`, a GitHub Release e as tags das imagens.
`frontend/package.json` e `backend/pom.xml` permanecem sob controle das equipes das aplicações.
A versão inicial registrada para releases é `0.1.0`.

## Workflows e gates

As responsabilidades estão separadas em três workflows:

- **CI** (`ci.yml`): roda em pull requests e pushes na `main`; executa lint, tipos, testes,
  cobertura, auditoria de dependências e builds do frontend e backend. Os checks agregadores
  `CI / Required` e `Security / Required` são os gates estáveis exigidos na proteção da branch;
- **Security** (`security.yml`): roda em pull requests, pushes na `main` e semanalmente; executa
  Semgrep, Dependency Review, testes de infraestrutura, Trivy, build das imagens, DAST bloqueante
  em um Compose efêmero e Cosign. Em pushes, aguarda a CI do mesmo SHA antes de publicar as imagens
  candidatas; o CD só é disparado depois que o DAST também aprova a revisão;
- **CD / Release** (`cd.yml`): somente pode ser iniciado por `workflow_dispatch`. Valida novamente
  que CI e Security aprovaram o HEAD atual da `main`, promove as imagens já assinadas, executa
  Release Please, gera SBOM/attestation e solicita aprovação do environment `production` antes do
  deploy. Não recompila as imagens.

Os gates preservados são:

1. frontend: instalação reproduzível, ESLint, verificação de tipos, testes Vitest com
   cobertura mínima de 70%, auditoria de dependências e build de produção;
2. backend: `mvn clean verify`, incluindo unitários, integração, Flyway, RBAC e gate JaCoCo de
   70% de cobertura de linhas;
3. segurança: SAST com Semgrep, CodeQL pelo Default Setup, `npm audit` e Dependency Review nas
   pull requests, bloqueando novas dependências de severidade HIGH/CRITICAL;
4. containers: build real das duas imagens;
5. Trivy centralizado: um único estágio verifica o repositório e as duas imagens, bloqueando
   secrets/misconfigurações e CVEs corrigíveis de severidade HIGH/CRITICAL;
6. registry e supply chain: somente imagens aprovadas são publicadas no GHCR, fixadas por digest,
   assinadas de forma keyless com Cosign/OIDC e acompanhadas de SBOM SPDX e attestation.
7. smoke de segurança: após o health check, verifica HTTPS, redirect, headers, cookies, Host/SNI,
   portas internas, endpoints administrativos, WAF e respostas de erro; falha crítica reprova o deploy;
8. DAST pré-release: o OWASP ZAP Baseline verifica uma aplicação efêmera criada pelo próprio
   workflow com Docker Compose. O resultado integra `Security / Required` e bloqueia o merge e a
   publicação da release quando uma regra `FAIL` de `.zap/rules-ephemeral.tsv` é encontrada;
9. monitoramento pós-deploy: depois de um deploy bem-sucedido, o ZAP verifica a URL HTTPS de
   produção e publica `zap-baseline-production-report`, sem alterar o resultado do deploy já
   concluído.

As imagens candidatas à release são construídas uma única vez pelo job `Security / Images`. O mesmo
artefato local é analisado pelo Trivy e, no push da `main` aprovado pela CI do mesmo SHA, publicado
como `sha-<commit>` e assinado. A promoção dessas imagens para uma release e o deploy só começam
depois que `Security / Required` confirma também o DAST. O job efêmero possui builds isolados, usados
exclusivamente pelo ZAP e nunca enviados ao registry. O `SECURITY_REFRESH` deriva do identificador da
execução e invalida somente a camada que executa `apk upgrade`, mantendo em cache as dependências
npm/Maven. O download inicial possui retentativas para tolerar indisponibilidades transitórias do
Maven Central.

O workflow Security também roda toda segunda-feira, capturando vulnerabilidades divulgadas depois
do merge. O CodeQL permanece habilitado pelo Default Setup do GitHub, sem uma segunda configuração
avançada conflitante. O Dependabot cobre npm, Maven, imagens Docker e GitHub Actions.

O `startup_failure` do CodeQL foi encerrado mantendo uma única configuração: o Default Setup para
Actions, Java/Kotlin e JavaScript/TypeScript. Em 17/11/2026, os checks dos PRs #400 e #401
concluíram com sucesso e disponibilizaram os resultados na área de Code Scanning. Não deve ser
adicionado um workflow avançado paralelo enquanto o Default Setup estiver ativo.

Para imagens Docker, o Dependabot monitora somente os diretórios que possuem `Dockerfile`
(`frontend/` e `backend/`). Não existe uma entrada Docker para a raiz porque ali há apenas arquivos
Compose; manter `directory: /` fazia cada execução terminar com `Dependabot couldn't find a
Dockerfile`. A imagem PostgreSQL usada no Compose permanece fixada por digest; suas atualizações
devem ser revisadas manualmente, pois esse manifesto não é tratado pelo ecossistema Docker do
Dependabot.

O `frontend/package-lock.json` é versionado e o workflow usa `npm ci`, garantindo uma instalação
reproduzível das dependências. O comando `npm run test:coverage` executa a suíte Vitest e publica
o diretório `frontend/coverage/` como o artefato `frontend-coverage-report`, mesmo quando o gate
falha, facilitando o diagnóstico. O job usa Node 24, compatível com os requisitos do Vitest 5 e do
jsdom 31. O Dependabot mantém `vitest`, `@vitest/coverage-v8` e `jsdom` no grupo
`frontend-test-tooling`, evitando PRs isolados com versões principais incompatíveis.

## Badges automáticos de cobertura

Depois que os jobs de frontend e backend terminam com sucesso em um push da `main`, a CI baixa
`coverage-summary.json` do Vitest e `jacoco.csv` do JaCoCo. O script
`scripts/generate-coverage-badges.mjs` soma os contadores cobertos e totais das duas aplicações,
produzindo percentuais consolidados e ponderados para linhas e branches. Resultados ausentes,
malformados, vazios ou inconsistentes interrompem o job antes de qualquer publicação.

Os arquivos `coverage-lines.svg`, `coverage-branches.svg` e `coverage.json` são publicados de forma
atômica no branch dedicado `coverage-badges` pela Git Data API. O README referencia esses SVGs
diretamente. Como CI e Security observam apenas `main`, o commit automático nesse branch não cria
loops, e nenhum PAT adicional é necessário: a publicação usa o `GITHUB_TOKEN` efêmero com permissão
`contents: write` limitada ao job de badges.

Os scans podem bloquear a primeira execução por vulnerabilidades já existentes nas dependências
das aplicações. Esse comportamento é intencional: a esteira não altera nem cria exceções para o
frontend/backend. A correção ou uma dispensa temporária documentada deve ser decidida pelas
respectivas equipes antes da promoção da imagem. Exceções no `.trivyignore.yaml` devem ser
temporárias, possuir justificativa, responsável (`responsible`), prazo (`expired_at`) e ser removidas
assim que a imagem ou a dependência corrigida estiver disponível. A validação executada em
`Security / Application` bloqueia exceções incompletas ou expiradas. Na revisão de 2026-11-16, as 16 exceções existentes
foram removidas após as imagens da última execução bem-sucedida da `main` apresentarem zero
achados HIGH/CRITICAL corrigíveis sem o arquivo de exceções. A revisão da issue #344, em 17/11/2026,
confirmou que o arquivo continua com `vulnerabilities: []`: não existe exceção ativa, justificativa
sem validade ou data de expiração pendente.

Na revisão da issue #596, em 15/12/2026, a exceção expirada da `CVE-2026-109908` foi removida.
Ela afetava o pacote Alpine `libfontenc` anterior à versão `1.1.10-r0`. O
[`Security / Images`](https://github.com/ifpebj-ti/gestao-refeitorio/actions/runs/49450561740/job/152223068952)
registrou o upgrade de `1.1.9-r0` para `1.1.10-r0` durante o build e o Trivy reportou zero
vulnerabilidades nas imagens de frontend e backend. A falha final dessa execução ocorreu depois do
scan, ao aguardar a CI do mesmo commit, e não no gate do Trivy. Como a versão corrigida já está nas
imagens, não há risco residual que justifique renovar a exceção.

## Smoke tests de segurança de produção

O job `CD / Deploy production` executa, depois da validação de saúde e antes de concluir:

```bash
bash scripts/tests/production-security-smoke-test.sh "$PRODUCTION_URL" "$REPORT_FILE"
```

O teste é somente leitura, exceto pelo logout idempotente usado para validar os atributos do cookie.
Ele não cria massa, não usa credenciais e não consulta dados autenticados. São gates críticos:
HTTPS, redirect seguro, política única de headers, cookie `Secure`/`HttpOnly`/`SameSite=Strict`, recusa
de Host/SNI/IP arbitrário, portas 3000/8080 fechadas, Swagger/Actuator não públicos, bloqueios do WAF
e ausência de banners/stack traces. O artifact `production-security-smoke-report` é publicado mesmo
quando o teste falha e fica retido por 30 dias.

## DAST com OWASP ZAP

### Gate em ambiente efêmero

O job `Security / DAST efêmero obrigatório` depende dos testes de segurança da aplicação e sobe
PostgreSQL, backend e frontend com `docker-compose.yml` e `docker-compose.dast.yml`. As credenciais
existem somente durante o job, o JWT é gerado aleatoriamente e nenhum secret de produção é utilizado.
As imagens de backend e frontend são construídas uma única vez no job `Security / Images`, verificadas
pelo Trivy e transferidas por artifact para o DAST, que as carrega e inicia com `--no-build`. Isso evita
downloads duplicados de dependências e garante que o ZAP examine exatamente as imagens aprovadas.
O PostgreSQL descartável usa credenciais locais exclusivas do job para migration e runtime e desabilita
TLS somente nessa rede efêmera; produção continua exigindo credenciais separadas e `sslmode=require`.
Os `HEALTHCHECK` das imagens e `docker compose up --wait` garantem que o ZAP só comece depois que os
três serviços estiverem saudáveis.

O scanner acessa o frontend pela bridge Docker do runner, conforme a orientação oficial para analisar
uma aplicação executada no host a partir do container do ZAP. As regras em
`.zap/rules-ephemeral.tsv` bloqueiam regressões pertencentes à aplicação, como ausência de CSP,
proteção contra clickjacking e conteúdo misto. HSTS, `X-Content-Type-Options` e atributos dos cookies
permanecem informativos nesse ambiente HTTP, porque sua fonte de verdade é a borda TLS; eles continuam
obrigatórios no smoke test e no monitoramento de produção.

`Security / Required` depende explicitamente desse job. Portanto, uma falha impede o merge e também
impede a promoção das imagens para uma release e a execução do CD. Os relatórios do ZAP ficam no
artefato
`zap-baseline-ephemeral-report`; os logs do Compose são publicados mesmo em caso de falha. O ambiente,
a rede e os volumes efêmeros são removidos ao final da execução.

### Monitoramento pós-deploy

O job `Security / Monitor OWASP ZAP em produção` é disparado pelo CD depois de um deploy concluído.
Também pode ser iniciado manualmente em **Actions → Security → Run workflow**, com `run_dast`
habilitado. Ele analisa a variável pública `PRODUCTION_URL`, não acessa o environment protegido nem
utiliza secrets de deploy.

Esse scan mantém as regras completas de `.zap/rules.tsv` e publica os relatórios HTML, Markdown e
JSON em `zap-baseline-production-report`. Como o bloqueio já ocorreu no ambiente efêmero antes da
release, o scan posterior é monitoramento contínuo (`fail_action: false`): achados permanecem visíveis
no relatório e devem gerar correção, mas não tentam reverter nem reprovar um deploy já concluído. A
action e a imagem do scanner permanecem fixadas por SHA e digest.

## Deploy e rollback

Em produção, a imagem `sha-<commit>` já analisada e assinada pelo workflow Security é verificada pelo
CD e promovida, sem rebuild, para as tags `X.Y.Z`,
`vX.Y.Z` e `latest`. O job usa o GitHub Environment
`production`, que pode exigir aprovação manual por meio de suas regras de proteção. O deploy é
executado somente quando o Release Please cria uma versão e o job `publish-release` promove e assina
as imagens correspondentes. Um push comum na `main`, sem nova release, não inicia deploy e não
acessa o environment de produção.

Antes de trocar os containers, o script valida as assinaturas das imagens de release e executa o
`docker compose pull`. Se uma dessas etapas falhar, o deploy termina com erro sem executar rollback
ou recriar containers: a versão que já está em produção permanece inalterada.

Imediatamente antes do primeiro `docker compose up`, o script registra que a troca dos containers
começou. A partir desse ponto, o servidor testa o Actuator e a página inicial por até 600 segundos
(`HEALTH_TIMEOUT_SECONDS`; a VM leva mais de 180 s para subir uma versão com migrations novas).
Falha de saúde restaura automaticamente a última tag bem-sucedida registrada no host, **exceto**
quando a versão nova já migrou o banco.

O overlay `docker-compose.prod.yml` repassa `IMAGE_TAG` ao backend como `APP_VERSION`. Assim, o
endpoint de versão e o menu lateral exibem exatamente a tag implantada. O mesmo ocorre no rollback,
porque `deploy-remote.sh` redefine e exporta `IMAGE_TAG` antes de recriar os containers. Nenhuma
variável adicional precisa ser cadastrada no `.env` da VM.

Rollback e migrations (#322): o Flyway não desfaz migrations, e uma migration destrutiva (como o
`DROP COLUMN` da V23) impede a imagem anterior de subir. Por isso o script lê a versão do Flyway
antes e depois do deploy: se ela avançou, o rollback de imagem é cancelado, a versão nova continua
rodando e o job falha com a mensagem e um diagnóstico (estado do container, reinícios, OOM e linhas
de erro do backend, com e-mails mascarados, porque o log do Actions é público).

Recuperação manual na VM, quando for preciso fixar uma versão:

```bash
cd /opt/gestao-refeitorio
export IMAGE_TAG=<versão>
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d backend frontend
docker compose -f docker-compose.yml -f docker-compose.prod.yml logs -f backend   # até "Started"
echo "$IMAGE_TAG" > .image-tag-docker-compose.prod   # passa a ser a versão de rollback
```

Quando a rede `lgtm_default` existe no servidor, o deploy também conecta o backend ao LGTM; a
observabilidade (agente OpenTelemetry, desligado por padrão) está descrita em
[OBSERVABILIDADE.md](OBSERVABILIDADE.md).

A aplicação é disponibilizada por Nginx em `https://gestao-refeitorio-ifpe.duckdns.org`, com `/`
encaminhado ao frontend e `/api/` ao backend. O TLS é fornecido pelo Let's Encrypt e sua renovação
foi validada com `certbot renew --dry-run`. O Compose, o vhost, os limites, timeouts, rate limiting e
as exclusões pontuais do ModSecurity estão versionados em `infra/nginx`. A pipeline executa
`nginx -t` com a mesma imagem fixada por digest; certificados e chaves permanecem exclusivamente na
VM. O procedimento de comparação, instalação, reload e rollback está em
[NGINX_PROXY.md](NGINX_PROXY.md).

## Configuração necessária no GitHub

Use o environment `production`; quando aplicável, configure required reviewers e restrinja o
deploy à branch protegida `main`. Cadastre:

| Environment | Secret/variable | Uso |
|---|---|---|
| production | `PRODUCTION_HOST`, `PRODUCTION_USER`, `PRODUCTION_SSH_KEY`, `PRODUCTION_SSH_KNOWN_HOSTS` | acesso SSH |
| repository | `PRODUCTION_URL` (variable) | URL HTTPS pública exibida no deployment e analisada pelo OWASP ZAP |
| repository | `RELEASE_PLEASE_TOKEN` | token de GitHub App/PAT para o PR de release disparar o CI |

`*_SSH_KNOWN_HOSTS` deve conter a chave do host previamente conferida; não use descoberta por
`ssh-keyscan` durante o deploy. No servidor, `/opt/gestao-refeitorio/.env` deve existir com os
segredos da aplicação. O usuário de deploy precisa executar sem senha somente o comando
`sudo -n bash /opt/gestao-refeitorio/deploy-proxy.sh`, usado para instalar e, se necessário, restaurar
a configuração do proxy. Se os pacotes GHCR forem privados, faça `docker login ghcr.io` no host com
uma credencial somente de leitura.

Sem `RELEASE_PLEASE_TOKEN`, o workflow usa `GITHUB_TOKEN` como fallback, mas o GitHub não dispara
novos workflows para o PR criado por esse token. Para que o PR automático receba os checks
obrigatórios, prefira um GitHub App token ou PAT de uma conta técnica com acesso mínimo a
contents e pull requests.

Proteja `main` exigindo os checks agregadores `CI / Required` e `Security / Required`; exija também
o CodeQL padrão se o plano do GitHub oferecer Advanced Security. Desabilite push direto e exija ao
menos uma revisão. Os agregadores mantêm nomes estáveis enquanto os jobs internos podem evoluir.

O ruleset ativo `Proteção da main` foi revisado em 17/11/2026. Ele bloqueia exclusão e force-push,
exige PR com uma aprovação, invalida aprovações após novos pushes, exige resolução das conversas e
requer branch atualizada com os checks `CI / Required`, `Security / Required` e `CodeQL`. A ownership
versionada está em `.github/CODEOWNERS` e as convenções estão em `CONTRIBUTING.md`.

## Evolução recomendada

1. ampliar os testes do frontend para os demais fluxos críticos e adicionar E2E em navegador;
2. acompanhar a evolução da cobertura em relatórios históricos e elevar os thresholds gradualmente;
3. publicar proveniência verificável da build e evoluir os controles da cadeia para SLSA;
4. monitorar a renovação do TLS (o backup/restore do PostgreSQL já está em [BACKUP_POSTGRES.md](BACKUP_POSTGRES.md));
5. adotar migração expand/contract para permitir rollback de aplicação após mudanças de schema
   (remover coluna/tabela só numa release posterior àquela que deixou de usá-la).
# Governança, migrations e monitoramento contínuo

Todo PR humano é bloqueado quando não possui título Conventional Commits, branch documentada ou vínculo
`Closes #`, `Fixes #` ou `Refs #`. Dependabot e a branch do Release Please são exceções explícitas. Como a
regra vale para cada novo PR, a rastreabilidade esperada da sprint é 100% (acima da meta de 90%).

O Trivy de imagens roda em PR/push e diariamente às 06:00 UTC; o scan pós-deploy permanece como
monitoramento. A investigação das falhas recentes em `main` encontrou dois eventos históricos já
tratados: indisponibilidade/HTTP 429 do Maven Central durante o build (Dockerfile possui retentativas) e
corridas na publicação de badges/espera entre workflows (scripts atuais usam repositório explícito e
permissões delimitadas). Os pushes mais recentes consultados estavam verdes.

A CI executa Flyway em PostgreSQL descartável e contém cenários de migration válida, checksum divergente
e SQL inválido. No deploy, `FlywayValidateMain` roda na imagem recém-publicada antes de
`compose up`; qualquer drift falha com mensagem clara e não troca containers. Flyway não desfaz migration
aplicada: nunca altere uma migration existente; crie uma nova migration corretiva. Se uma migration já
foi aplicada e o health check falhar, o deploy cancela rollback de imagem incompatível e preserva o
diagnóstico para correção roll-forward.
