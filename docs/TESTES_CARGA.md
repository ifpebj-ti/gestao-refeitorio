# Testes de carga do backend (k6)

Scripts criados na #567 e execução controlada consolidada na #566, feitos com o [k6](https://k6.io). Os scripts e o
passo a passo para rodar estão em [tests/k6/README.md](../tests/k6/README.md). A suíte automatizada coleta CPU e
memória do backend e do PostgreSQL durante cada fluxo e gera um relatório Markdown junto aos resultados do k6.

## Objetivo

Medir o tempo de resposta e a taxa de erro dos fluxos mais usados do sistema com vários usuários ao mesmo tempo, e
encontrar o ponto em que o backend deixa de atender bem.

| Script | Fluxo medido |
|---|---|
| `login.js` | Login local com e-mail e senha (`POST /api/auth/local`). |
| `leitura.js` | Catálogo (`GET /api/produtos`), histórico paginado (`GET /api/movimentacoes`) e relatório do mês (`GET /api/relatorios/mensal`). |
| `escrita.js` | Entrada (`POST /api/movimentacoes/entrada`) seguida de uma saída menor no mesmo produto e local (`POST /api/movimentacoes/saida`). |

Cada usuário virtual (VU) entra com a própria conta (`carga-01` a `carga-60`, perfil `NUTRICIONISTA`) e espera 1 s
entre uma iteração e outra, como uma pessoa faria.

| Cenário | Usuários virtuais | Duração |
|---|---|---|
| `smoke` | 1 | 30 s |
| `carga` | sobe até 20 em 1 min e fica 5 min em 20 | cerca de 6,5 min |
| `pico` | sobe até 60 em 30 s e fica 1 min em 60 | 2 min |

Critérios de aprovação, iguais em todos os cenários: p95 abaixo de 500 ms (no geral e por endpoint), erro HTTP abaixo
de 1% e mais de 99% dos `check` passando. No `pico`, os critérios servem de referência: o cenário existe para achar o
limite, e não para passar.

## Ambiente

| Item | Valor |
|---|---|
| Máquina | Notebook com Windows 11 e Docker Desktop (WSL2): 4 CPUs e 3,8 GiB de memória para o Docker |
| Backend | Imagem do `docker-compose.yml` (OpenJDK 25.0.5), sem limite de CPU ou memória no container |
| Banco | PostgreSQL 16.15, com as migrations do Flyway e o catálogo inicial (86 produtos) |
| Pool de conexões | Padrão do HikariCP (10 conexões), sem ajuste no `application.yml` |
| k6 | `grafana/k6:2.4.0`, fixado por digest e executado em container **na mesma máquina** do backend |
| Data | 03/12/2026 |

O k6 e o backend disputaram as mesmas 4 CPUs. No servidor, os números tendem a ser melhores. Já os valores
relativos, como qual endpoint é mais lento e em que ponto o tempo sobe, valem para os dois ambientes.

### Validação da automação da #566 (08/12/2026)

A suíte automatizada foi validada com o cenário `smoke` em ambiente Docker isolado. Os três fluxos passaram nos
thresholds, com 0% de erros HTTP e 100% dos checks aprovados:

| Fluxo | Requisições | req/s | p95 | p99 | CPU máxima do backend | Memória máxima do backend |
|---|---:|---:|---:|---:|---:|---:|
| login | 27 | 0,9 | 160,3 ms | 536,3 ms | 68,2% | 535,6 MiB |
| leitura | 85 | 2,8 | 53,3 ms | 139,6 ms | 127,7% | 546,1 MiB |
| escrita | 60 | 1,9 | 149,7 ms | 245,3 ms | 82,4% | 552,0 MiB |

O pico de CPU da leitura indica trabalho paralelo em mais de um núcleo, sem impacto nos thresholds do smoke. O
relatório também registrou CPU e memória do PostgreSQL, throughput, latências e os resumos JSON de cada fluxo.

### O que foi desligado e por quê

O overlay `docker-compose.k6.yml` desliga duas proteções, **só no ambiente de teste**:

- **Limite de requisições por usuário** (`LIMITE_REQUISICOES_POR_MINUTO`, #487, padrão de 300 por minuto).
- **Alertas de leitura anômala e de enumeração** (#443).

Com elas ligadas, o k6 mediria as proteções (respostas 429 e alertas no log), e não o desempenho da aplicação. O
`scripts/tests/pipeline-config-test.sh` falha se esse overlay aparecer no `cd.yml` ou no `deploy-remote.sh`, então ele
não chega à produção.

## Resultados

Os tempos estão em milissegundos. "req/s" é a média de requisições por segundo no cenário inteiro.

### Cenário `carga` (até 20 usuários): aprovado

| Script | Requisições | req/s | Mediana | p95 | p99 | Máx. | Erro HTTP | Critérios |
|---|---|---|---|---|---|---|---|---|
| login | 6.054 | 15,5 | 125 | 207 | 306 | 736 | 0% | OK |
| leitura | 17.684 | 45,3 | 29 | 161 | 274 | 976 | 0% | OK |
| escrita | 13.439 | 34,4 | 12 | 21 | 30 | 281 | 0% | OK |

Por endpoint da leitura:

| Endpoint | Mediana | p95 | p99 |
|---|---|---|---|
| `GET /api/produtos` | 101 | 224 | 428 |
| `GET /api/movimentacoes` | 23 | 55 | 83 |
| `GET /api/relatorios/mensal` | 18 | 42 | 65 |

### Cenário `pico` (até 60 usuários): limite encontrado

| Script | Requisições | req/s | Mediana | p95 | p99 | Máx. | Erro HTTP | Critérios |
|---|---|---|---|---|---|---|---|---|
| login | 3.081 | 25,5 | 814 | 1.478 | 1.843 | 2.952 | 0% | falhou no p95 |
| leitura | 4.476 | 37,2 | 321 | 3.163 | 3.591 | 4.145 | 0% | falhou no p95 |
| escrita | 10.529 | 87,0 | 13 | 42 | 74 | 172 | 0% | OK |

Por endpoint da leitura:

| Endpoint | Mediana | p95 | p99 |
|---|---|---|---|
| `GET /api/produtos` | 2.668 | 3.519 | 3.736 |
| `GET /api/movimentacoes` | 126 | 224 | 292 |
| `GET /api/relatorios/mensal` | 372 | 542 | 659 |

Mesmo no pico, nenhuma requisição deu erro e todos os `check` passaram: o backend ficou mais lento, mas não falhou.

### Cenário `smoke` (1 usuário)

Todos os scripts tiveram 0% de erro. O único critério que falhou foi o p95 do `GET /api/produtos` (671 ms), porque
o smoke rodou logo depois de o backend subir, antes de o Java otimizar o código mais usado. No cenário `carga`, com
o backend já aquecido, o mesmo endpoint ficou com p95 de 224 ms.

## Análise

1. **A escrita é o fluxo mais rápido e o mais estável.** Entrada e saída ficaram abaixo de 45 ms no p95 até com 60
   usuários, e a vazão subiu de 34 para 87 req/s. A trava de saldo por produto e local (#475) não pesou: toda saída
   passou com 201.
2. **A listagem de produtos é o gargalo.** Para cada produto, o `ProdutoServiceImpl` faz três consultas à parte:
   saldo total, se existem movimentações e se o produto está em algum cardápio. Com 86 produtos, são cerca de 258
   consultas por listagem (problema N+1). Com 20 usuários isso ainda cabe no pool de 10 conexões. Com 60, as
   requisições ficam esperando conexão livre, e o p95 vai a 3,5 s. Como o saldo é uma soma sobre as movimentações, o
   tempo também cresce com o volume do banco. Corrigido na #573: veja [Depois da #573](#depois-da-573).
3. **O relatório mensal cresce com o volume de movimentações do mês.** A leitura do `pico` rodou depois da escrita do
   `carga`, com cerca de 13 mil movimentações a mais, todas no mês corrente. Para separar volume de concorrência,
   rodamos de novo o smoke da leitura com o banco cheio (cerca de 24 mil movimentações): com 1 usuário, a mediana do
   relatório passou de 18 ms para 176 ms. O p95 de 542 ms no pico vem dessa soma, mais dados e mais disputa pelo
   banco com a listagem de produtos. Esse volume é muito maior que o que a cozinha registra num mês, então o teste é
   pessimista.
4. **O login é lento de propósito.** A senha é conferida com BCrypt, que é caro por desenho para dificultar ataque
   de força bruta. Com 20 usuários, o p95 é de 207 ms. Com 60 logins por segundo, a CPU satura e o p95 vai a 1,5 s.
   Na prática, cada pessoa faz login uma vez por sessão, e 60 logins simultâneos não acontecem no uso da cozinha. Não
   recomendamos baixar o custo do BCrypt.
5. **O histórico paginado escala bem.** Com 60 usuários, o p95 ficou em 224 ms, porque a página tem tamanho fixo.
   Parte desse resultado vinha de a listagem de produtos segurar as outras requisições na fila: depois da #573, o
   histórico passou a disputar o banco com as demais leituras (veja abaixo).

**Conclusão:** para o uso esperado (nutricionista e equipe da cozinha, bem abaixo de 20 pessoas ao mesmo tempo), o
backend atende com folga e sem erros. O primeiro ponto a melhorar, se o número de usuários crescer, era a listagem
de produtos, corrigida na #573.

## Depois da #573

A #573 trocou as 3 consultas por produto da listagem por 3 consultas no total: os produtos, os saldos de todos eles
numa consulta agrupada e os que estão em algum cardápio. Os cenários foram repetidos na mesma máquina, num banco
recém-criado e na mesma ordem da primeira medição.

`GET /api/produtos`:

| Cenário | Mediana antes | Mediana depois | p95 antes | p95 depois | p99 antes | p99 depois |
|---|---|---|---|---|---|---|
| `smoke` (1 usuário) | 282 | 59 | 671 | 231 | — | 1.584 |
| `carga` (20 usuários) | 101 | 13 | 224 | 30 | 428 | 52 |
| `pico` (60 usuários) | 2.668 | 514 | 3.519 | 1.122 | 3.736 | 1.481 |

O p99 do `smoke` depois vem da primeira chamada, com o backend ainda frio (máximo de 2 s), e não aparece nos outros
cenários. Com a correção, o smoke da leitura passou em todos os critérios.

Leitura inteira (`leitura.js`):

| Cenário | req/s antes | req/s depois | p95 antes | p95 depois | Critérios depois |
|---|---|---|---|---|---|
| `carga` (20 usuários) | 45,3 | 50,0 | 161 | 38 | OK |
| `pico` (60 usuários) | 37,2 | 53,9 | 3.163 | 1.041 | falhou no p95 |

No `pico` depois da correção, por endpoint: `GET /api/produtos` com p95 de 1.122 ms, `GET /api/movimentacoes` com
802 ms e `GET /api/relatorios/mensal` com 1.098 ms, ainda com 0% de erro.

O que mudou no pico:

- **A listagem deixou de ser o único gargalo.** Antes, cada listagem ocupava conexões do pool por segundos, e as
  outras requisições esperavam atrás dela. Agora o backend atende 45% mais requisições por segundo (de 37,2 para
  53,9), e o tempo se espalha pelos três endpoints de leitura.
- **O limite agora é a CPU do banco.** Medindo os containers numa nova execução da leitura no pico, o PostgreSQL usou
  em média 195% de CPU (pico de 314%, das 4 CPUs da máquina) e o backend, 45%. As três leituras somam movimentações
  (o saldo de cada produto e o resumo do mês) e, nesse momento, o banco tinha cerca de 13 mil movimentações, todas
  no mês corrente. O k6 rodava na mesma máquina e também disputava a CPU.
- **Os outros scripts não usam o código alterado.** As diferenças no login e na escrita entre as duas medições
  (por exemplo, o p95 da escrita no pico, de 42 para 96 ms) são variação entre execuções no notebook.

Para o uso esperado, o cenário `carga` passa com folga. O pico com 60 usuários, todos lendo sem parar sobre um
volume de dados acima do real, continua acima de 500 ms. Melhorar esse caso exigiria reduzir o custo das somas no
banco (por exemplo, guardar o resultado por alguns segundos ou rever os índices dessas consultas), o que fica fora
desta issue.

## Conferências

- **Sem o overlay, o limite de requisições funciona.** Rodamos um script com um único usuário fazendo requisições
  sem pausa, por 70 s, contra `GET /api/movimentacoes`:
  - com o overlay: 2.523 requisições (cerca de 2.160 por minuto), 0% de erro;
  - sem o overlay (limite padrão de 300 por minuto): 529 respostas 200 e 5.728 respostas 429. O critério de erro
    falhou e o k6 terminou com código 99.
- **O overlay não vai para o deploy.** Com uma linha citando o `docker-compose.k6.yml` no `cd.yml`, o
  `scripts/tests/pipeline-config-test.sh` falha com "docker-compose.k6.yml não pode ser enviado nem usado no deploy".

## Como reproduzir

Siga o [tests/k6/README.md](../tests/k6/README.md), preferencialmente com
`bash scripts/run-k6-load-tests.sh full`. Para repetir as condições deste documento, rode os cenários na
mesma ordem (`smoke`, depois `carga` e depois `pico`, cada um com `login`, `leitura` e `escrita`) num banco recém-criado.
Como a escrita aumenta o volume de movimentações, a ordem muda os números da leitura.

Cada execução grava os seguintes artefatos, próprios para anexar à issue ou a uma execução do GitHub Actions:

- `relatorio.md`: throughput, p95, p99, erros, checks, CPU, memória e gargalos detectados;
- `recursos.csv`: série temporal de CPU e memória por container, coletada a cada 2 segundos;
- `<fluxo>-<cenario>.json`: resumo completo produzido pelo k6;
- `<fluxo>-<cenario>.log`: saída legível da execução;
- `execucao.txt`: cenário, revisão Git, imagem do k6 e informações do ambiente.
