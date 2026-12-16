# Gestão de Refeitório — IFPE Campus Belo Jardim

[![CI](https://github.com/ifpebj-ti/gestao-refeitorio/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/ifpebj-ti/gestao-refeitorio/actions/workflows/ci.yml)
[![Security](https://github.com/ifpebj-ti/gestao-refeitorio/actions/workflows/security.yml/badge.svg?branch=main)](https://github.com/ifpebj-ti/gestao-refeitorio/actions/workflows/security.yml)
[![CD / Release](https://github.com/ifpebj-ti/gestao-refeitorio/actions/workflows/cd.yml/badge.svg?branch=main)](https://github.com/ifpebj-ti/gestao-refeitorio/actions/workflows/cd.yml)
[![Release](https://img.shields.io/github/v/release/ifpebj-ti/gestao-refeitorio)](https://github.com/ifpebj-ti/gestao-refeitorio/releases)
[![Licença](https://img.shields.io/github/license/ifpebj-ti/gestao-refeitorio)](LICENSE)
[![Coverage lines](https://raw.githubusercontent.com/ifpebj-ti/gestao-refeitorio/coverage-badges/coverage-lines.svg)](docs/TESTES.md)
[![Coverage branches](https://raw.githubusercontent.com/ifpebj-ti/gestao-refeitorio/coverage-badges/coverage-branches.svg)](docs/TESTES.md)
[![Maintainability: Excellent](https://img.shields.io/badge/Maintainability-Excellent-brightgreen)](docs/QUALIDADE_CODIGO.md)
[![Reliability: Excellent](https://img.shields.io/badge/Reliability-Excellent-brightgreen)](docs/QUALIDADE_CODIGO.md)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-6DB33F)
![Next.js 16](https://img.shields.io/badge/Next.js-16-black)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-336791)

Plataforma web, responsiva para celular, de controle de estoque da cozinha do campus: produtos, entradas e saídas por local de armazenamento, produção interna, validade e alertas, cardápio com projeção de consumo, notas de recebimento e relatórios.

**Aplicação em produção:** https://gestao-refeitorio-ifpe.duckdns.org
O login é feito com uma conta Google previamente cadastrada ou com e-mail e senha definidos pelo ADMIN.

**Links rápidos:** [Aplicação](https://gestao-refeitorio-ifpe.duckdns.org) · [Wiki](https://github.com/ifpebj-ti/gestao-refeitorio/wiki) · [Protótipo (Figma)](https://www.figma.com/design/4ndEJajgHfDGwRlFqvI7so/Gest%C3%A3o-Refeit%C3%B3rio---Esbo%C3%A7o-Baixa-Fidelidade?node-id=0-1&t=lGlpIrKxmdAmCb68-1) · [Board do projeto](https://github.com/orgs/ifpebj-ti/projects/44) · [Slides das sprints (Canva)](https://canva.link/ustmtgp8jaz1lkr) · [Documentação técnica](#documentação)

## Sumário

- [Para os professores: testes com usuário e senha](#para-os-professores-testes-com-usuário-e-senha)
- [Funcionalidades](#funcionalidades)
- [Perfis de acesso](#perfis-de-acesso)
- [Arquitetura e stack](#arquitetura-e-stack)
- [Como rodar localmente](#como-rodar-localmente)
- [Variáveis de ambiente](#variáveis-de-ambiente)
- [Segurança](#segurança)
- [CI/CD](#cicd)
- [Documentação](#documentação)
- [Equipe](#equipe)
- [Licença](#licença)

---

## Para os professores: testes com usuário e senha

Além do Google, a aplicação aceita login com **e-mail e senha** em todos os ambientes, inclusive na aplicação publicada (homologação). Nenhuma senha fica no repositório: as contas de teste de cada perfil são criadas pelo ADMIN, e as credenciais são entregues por canal privado.

### Como as contas de teste são criadas

1. Um **ADMIN local** (e-mail e senha, sem Google) é criado na subida da aplicação a partir das variáveis `ADMIN_LOCAL_EMAIL`, `ADMIN_LOCAL_NOME` e `ADMIN_LOCAL_SENHA`, definidas só no `.env` do servidor.
2. O ADMIN cadastra os usuários de teste como **contas locais** (`POST /api/usuarios` com `"provedorAutenticacao": "LOCAL"`). O sistema gera a senha inicial e a envia só para o e-mail da conta: nem o ADMIN a conhece, e ela nunca aparece na resposta da API. Se o e-mail falhar, a resposta traz `conviteEnviado: false` e o ADMIN usa `POST /api/usuarios/{id}/convite`, que gera e envia uma senha nova. Cada conta entra por um provedor só: conta local entra só com senha, e conta do Google (o padrão quando o campo não vem) não pode ter senha (409).
3. O professor recebe a senha no e-mail da conta de teste.
4. Se o professor perder a senha, o ADMIN usa `PUT /api/usuarios/{id}/senha`, sem corpo: o sistema gera uma senha nova, envia ao e-mail da conta e a anterior deixa de funcionar.
5. Ao fim dos testes, o ADMIN revoga o acesso desativando a conta ou com `DELETE /api/usuarios/{id}/senha?confirmacao=true`. Sem senha, a conta local fica sem nenhum acesso até ganhar uma senha nova.

### Como obter o token

Troque a URL por `http://localhost:8080/api/auth/local` se estiver rodando na sua máquina.

bash:

```bash
curl -s -X POST https://gestao-refeitorio-ifpe.duckdns.org/api/auth/local \
  -H "Content-Type: application/json" \
  -d '{"email":"EMAIL_RECEBIDO","senha":"SENHA_RECEBIDA"}'
```

PowerShell:

```powershell
$resposta = Invoke-RestMethod -Method Post -Uri https://gestao-refeitorio-ifpe.duckdns.org/api/auth/local `
  -ContentType "application/json" `
  -Body '{"email":"EMAIL_RECEBIDO","senha":"SENHA_RECEBIDA"}'
$resposta.token
```

- A resposta traz o campo `token`, que vai no cabeçalho `Authorization: Bearer <token>`.
- E-mail inexistente, senha errada, conta do Google, conta local sem senha ou usuário inativo devolvem **401**, sempre com a mesma mensagem.
- Após **5 tentativas erradas seguidas** para o mesmo e-mail **vindas do mesmo IP**, o login desse e-mail fica bloqueado **para aquele IP** por **15 minutos** (**429**, com `Retry-After`). Quem tenta de outro IP, com a senha certa, entra normalmente.
- Com **20 tentativas erradas** para o mesmo e-mail **somando todos os IPs**, a conta fica bloqueada para todos por 15 minutos, e os ADMINs recebem um aviso por e-mail (no máximo um por hora para cada conta).
- Redefinir a senha libera os bloqueios na hora.
- Em produção o Swagger fica desligado; localmente ele está em http://localhost:8080/swagger-ui.html (**Authorize** → colar o token).

### Resultados esperados

| Teste | NUTRICIONISTA | COZINHA | Sem token |
|---|---|---|---|
| `GET /api/produtos` | 200 | 200 | 401 |
| `GET /api/remetentes` | 200 | **403** | 401 |
| `GET /api/usuarios` | **403** | **403** | 401 |

- **401:** a requisição não tem token válido (ausente, inválido ou expirado).
- **403:** o token é válido, mas o perfil não tem permissão para o endpoint.

A checagem de perfil acontece antes da leitura e da validação do corpo. Quem não tem permissão recebe 403 com qualquer corpo, mesmo vazio ou malformado, sem as mensagens de validação. Só quem tem permissão recebe o 400 com os campos inválidos.

### Paginação e limite de requisições

- As listagens de usuários, produtos, movimentações, notas e remetentes aceitam `?page=0&size=20&sort=campo,asc` e então respondem `{"content": [...], "page", "size", "totalElements", "totalPages"}`.
  - O `size` padrão é 20, e acima de 100 é limitado a 100.
  - O `sort` aceita só os campos de cada listagem, como `nome` ou `data`.
  - Valor inválido devolve 400.
  - Sem `page` nem `size`, a listagem devolve a lista inteira, como antes.
- Cada usuário logado pode fazer até 300 requisições por minuto, valor configurável em `LIMITE_REQUISICOES_POR_MINUTO`. Acima disso, a resposta é **429**, com o cabeçalho `Retry-After` em segundos. Requisições sem login, como o login e o mural das TVs, não contam.

### Permissões por endpoint

A autorização é validada sempre no backend, com `@PreAuthorize` em cada endpoint. Esconder telas no frontend é só conveniência.

| Endpoint | Perfis permitidos |
|---|---|
| `POST /api/auth/google`, `POST /api/auth/logout` | público |
| `POST /api/auth/local` | público (login com e-mail e senha; bloqueio após 5 erros do mesmo IP ou 20 de vários IPs) |
| `GET /api/auth/me` | qualquer perfil autenticado |
| `GET /api/versao` (versão da aplicação em execução) | qualquer perfil autenticado |
| `GET /api/produtos`, `GET /api/produtos/{id}`, `GET /api/produtos/{id}/saldo-por-local`, `GET /api/produtos/{id}/movimentacoes` | qualquer perfil autenticado |
| `POST /api/produtos`, `PATCH /api/produtos/{id}/unidade-medida`, `.../quantidade-minima`, `.../valor-referencia`, `.../controle-validade`, `DELETE /api/produtos/{id}` | `NUTRICIONISTA` |
| `GET /api/locais-armazenamento` | qualquer perfil autenticado |
| `POST /api/movimentacoes/entrada` | `NUTRICIONISTA` |
| `POST /api/movimentacoes/saida` | `NUTRICIONISTA`, `COZINHA` |
| `GET /api/movimentacoes` (histórico completo) | `NUTRICIONISTA`, `COZINHA` |
| `POST /api/movimentacoes/{id}/foto`, `GET /api/movimentacoes/{id}/foto` | `NUTRICIONISTA` (qualquer movimentação), `COZINHA` (só as que ela registrou; nas demais, 404) |
| `POST /api/producoes-internas` | `NUTRICIONISTA`, `COZINHA` |
| `POST /api/cardapios`, `PUT /api/cardapios/{id}`, `DELETE /api/cardapios/{id}` | `NUTRICIONISTA` (um cardápio por data e refeição) |
| `GET /api/cardapios`, `GET /api/cardapios/{id}`, `GET /api/cardapios/projecao-consumo` | qualquer perfil autenticado |
| `PUT /api/cardapio-semanal` (salvar a grade da semana) | `NUTRICIONISTA` |
| `GET /api/cardapio-semanal` (grade completa, com insumos) | `NUTRICIONISTA`, `COZINHA` |
| `GET /api/cardapio-semanal/mural` (TVs: pratos, horário e observações) | público |
| `/api/notas/**` | `NUTRICIONISTA` |
| `/api/remetentes/**` | `NUTRICIONISTA` |
| `/api/relatorios/**` (mensal, PDF, Excel e consumo) | `NUTRICIONISTA` |
| `PUT /api/usuarios/{id}/senha` (gera uma senha nova e envia por e-mail), `DELETE /api/usuarios/{id}/senha?confirmacao=true` (remove a senha local); só para conta local | `ADMIN` |
| `PATCH /api/usuarios/{id}/desativar?confirmacao=true`, `PATCH /api/usuarios/{id}/reativar` | `ADMIN` (o ADMIN não pode desativar a própria conta) |
| `POST /api/usuarios/{id}/anonimizar` (só conta desativada; troca nome e e-mail, sem volta) | `ADMIN` |
| `GET /api/auditoria` (trilha de auditoria, paginada, com filtros por período, ação, ator e alvo) | `ADMIN` |
| `/api/usuarios/**` | `ADMIN` |

---

## Funcionalidades

- Cadastro de produtos com categoria, unidade de medida, valor de referência, quantidade mínima e controle de validade. Um produto por nome: "Açúcar Cristal", "acucar cristal" e " AÇÚCAR  CRISTAL " são o mesmo insumo, e o segundo cadastro devolve 409.
- Entradas, conferidas pela nutricionista, com origem (externa, agroindústria ou interna), lote, validade e foto opcional.
- Saídas por consumo, perda, descarte ou outro motivo.
- Saldo calculado por produto **e** por local de armazenamento, sem permitir saldo negativo, nem com duas saídas registradas ao mesmo tempo.
- Produção interna, com setor de origem e responsável.
- Alertas de estoque baixo e de validade próxima, por job diário e, opcionalmente, por e-mail.
- Cardápio com projeção de consumo (quantidade por pessoa × pessoas estimadas) e tela para TV.
- Notas de recebimento vinculadas às entradas, com cadastro de remetentes.
- Relatório mensal consolidado, exportação em PDF e Excel e gráfico de consumo por período. Relatórios e projeção de consumo aceitam até 366 dias por consulta, e qualquer consulta por data aceita de 01/01/2020 até o fim do ano seguinte (fora disso, 400).
- Gestão de usuários pelo ADMIN, com convite por e-mail, controle do primeiro acesso, desativação e reativação. O ADMIN não consegue desativar a própria conta nem tirar de si o perfil de administrador, para o sistema não ficar sem ADMIN.

## Perfis de acesso

| Perfil | Quem é | O que faz |
|---|---|---|
| `ADMIN` | Equipe técnica (TI) | Só gerencia usuários e suas senhas locais; não opera estoque nem catálogo. |
| `NUTRICIONISTA` | Nutricionista do campus | Gerencia o catálogo, confere entradas, cardápios, notas e relatórios. |
| `COZINHA` | Equipe da cozinha | Registra saídas, produção interna e fotos; consulta o estoque. |

Não existe auto-cadastro: um usuário só entra se o ADMIN já tiver cadastrado o e-mail dele. Pelo Google, um e-mail não cadastrado recebe 403. Pelo login com e-mail e senha, só entra quem tem uma senha local definida pelo ADMIN (ou o ADMIN local criado pelas variáveis de ambiente). O e-mail é sempre comparado sem diferenciar maiúsculas e minúsculas: `Fulano@IFPE.edu.br` e `fulano@ifpe.edu.br` são a mesma conta.

## Arquitetura e stack

| Camada | Tecnologias |
|---|---|
| Frontend | Next.js 16, React 19, TypeScript 6, Tailwind CSS 4 |
| Backend | Java 21, Spring Boot 4.1, Spring Security, Spring Data JPA, Flyway |
| Banco de dados | PostgreSQL 16 (as fotos também ficam no banco, em tabela própria) |
| Autenticação | Google OAuth2/OIDC ou e-mail e senha (BCrypt) + JWT próprio da aplicação; RBAC com `@PreAuthorize` |
| Infraestrutura | Docker Compose, Nginx com TLS (Let's Encrypt), VMs na OCI, Portainer |
| Observabilidade | OpenTelemetry, Grafana, Loki, Tempo e Mimir (LGTM) |
| CI/CD e segurança | GitHub Actions, Release Please, Semgrep, Trivy, CodeQL, Dependabot, Cosign |

### Diagrama de Arquitetura

```mermaid
flowchart TB
    subgraph Clientes["Clientes e Dispositivos"]
        Browser["Navegador Web / Mobile<br/>(Admin, Nutricionista, Cozinha)"]
        SmartTV["Smart TVs<br/>(Cozinha e Refeitório)"]
    end

    subgraph Externos["Serviços Externos"]
        GoogleOIDC["Google Identity Services<br/>(OAuth2 / OIDC)"]
        SMTP["Servidor SMTP / Mailpit<br/>(Convites e Alertas)"]
    end

    subgraph OCI["VM de Produção (OCI) / Ambiente Docker"]
        Nginx["Nginx Reverse Proxy<br/>(TLS 1.2/1.3 Let's Encrypt)"]

        subgraph AppContainers["Rede Interna Docker (127.0.0.1)"]
            Frontend["Frontend: Next.js 16 (App Router)<br/>Porta 3000 | Security Headers & CSP"]
            Backend["Backend: Spring Boot 4.1 / Java 21<br/>Porta 8080 | Spring Security + JWT + RBAC<br/>Login Google ou e-mail e senha (BCrypt)"]
            Postgres[("PostgreSQL 16<br/>Dados + Fotos (BYTEA) + Flyway V1..V25")]
        end

        subgraph Observabilidade["Rede LGTM (Opcional)"]
            Otel["OpenTelemetry Java Agent<br/>(Traces, Métricas e Logs -> Tempo/Mimir/Loki)"]
        end
    end

    Browser -->|"HTTPS (443)"| Nginx
    SmartTV -->|"HTTPS (443)"| Nginx
    Nginx -->|"Rota / (Proxy)"| Frontend
    Nginx -->|"Rota /api/* (Proxy)"| Backend
    Frontend -->|"REST API (Bearer JWT / Cookie CSRF)"| Backend
    Browser -.->|"Login OAuth2"| GoogleOIDC
    Backend -->|"Valida id_token"| GoogleOIDC
    Backend -->|"JPA / JDBC (5432)"| Postgres
    Backend -->|"STARTTLS (587)"| SMTP
    Backend -.->|"OTLP HTTP"| Otel
```

As decisões arquiteturais detalhadas (ADRs) estão registradas em [docs/adr/](docs/adr/README.md).

O backend é organizado em camadas, sempre na ordem controller → service → repository:

```
backend/src/main/java/br/ifpe/gestaorefeitorio/
├── controller/   # recebe a requisição, valida o DTO, chama o service
├── service/      # regras de negócio (interface + implementação)
├── repository/   # acesso a dados (Spring Data JPA)
├── model/        # entidades JPA e enums de domínio
├── dto/          # DTOs de requisição (validados) e de resposta
├── security/     # Google OAuth2, senha local (BCrypt), JWT, filtros, RBAC
├── job/          # jobs agendados (alertas, inicializadores)
└── exception/    # exceções de domínio e handler global
```

O modelo de dados, com diagrama, dicionário e regras de integridade, está em [docs/MODELAGEM_DADOS.md](docs/MODELAGEM_DADOS.md).

## Como rodar localmente

```bash
cp .env.example .env      # defina ao menos JWT_SECRET (32+ caracteres) e DB_PASSWORD
docker compose up -d --build
```

| Serviço | Endereço |
|---|---|
| Frontend | http://localhost:3000 |
| Backend | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui.html |
| Health check | http://localhost:8080/actuator/health |
| Mailpit (e-mails de dev) | http://localhost:8025 |

O `docker-compose.override.yml`, aplicado automaticamente em dev, publica as portas e sobe o Mailpit, que captura os e-mails enviados. As migrations do Flyway rodam sozinhas na subida.

O guia completo está em [GUIA_EXECUCAO.md](GUIA_EXECUCAO.md). Ele cobre como rodar só o backend, como rodar os testes (Testcontainers) e a solução de problemas no Windows.

## Variáveis de ambiente

Os valores ficam no `.env`, que não é versionado. O modelo é o [.env.example](.env.example).

| Variável | Uso |
|---|---|
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Banco PostgreSQL (`DB_PASSWORD` obrigatória: não há senha padrão) |
| `JWT_SECRET` | Assinatura dos tokens (obrigatório em qualquer profile, 32+ caracteres) |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Login com Google |
| `APP_URL_FRONTEND` | Origens aceitas no CORS (separadas por vírgula) |
| `APP_URL_LOGIN` | Link da tela de login enviado no convite |
| `APP_VERSION` | Versão exibida no menu lateral (`GET /api/versao`); em produção vem da tag implantada; sem ela, `dev` |
| `ADMIN_INICIAL_EMAIL`, `ADMIN_INICIAL_NOME` | Primeiro ADMIN via Google, criado se não houver nenhum ativo |
| `ADMIN_LOCAL_EMAIL`, `ADMIN_LOCAL_NOME`, `ADMIN_LOCAL_SENHA` | ADMIN com login por e-mail e senha (senha com 12+ caracteres), criado na subida se o e-mail não existir; nunca sobrescreve uma senha já definida |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | SMTP |
| `ALERTA_EMAIL_HABILITADO` | Envio dos alertas por e-mail (`false` = só registra no log) |
| `LIMITE_REQUISICOES_POR_MINUTO` | Requisições por minuto de cada usuário logado; acima disso, 429 (opcional, padrão 300) |

## Segurança

- Login via Google (o backend valida o `id_token` junto ao Google) ou com e-mail e senha, guardada só como hash BCrypt, com bloqueio de 15 minutos após 5 tentativas erradas do mesmo IP (ou 20 vindas de vários IPs, com aviso ao ADMIN). O IP vem do `X-Real-IP` repassado pelo Nginx, aceito só quando a conexão chega da rede interna. Nos dois casos o backend emite o próprio JWT. A senha local é definida e revogada apenas pelo ADMIN. A decisão de aceitar os dois formatos de login está registrada no [ADR 0001](docs/adr/0001-autenticacao-hibrida-google-oidc-e-jwt-local.md).
- Respostas diferentes para requisição não autenticada (401) e para perfil sem permissão (403). E-mail não cadastrado e usuário inativo recebem a mesma resposta genérica, para não revelar quais contas existem.
- Entrada validada por Bean Validation nos DTOs, com tamanhos e valores máximos alinhados às colunas do banco. O que ainda for recusado pelo banco responde 400 com mensagem genérica, sem detalhes internos. Consultas sempre parametrizadas (JPA). Fotos aceitas só em JPEG ou PNG, com o tipo conferido pela assinatura do arquivo (e não pelo nome ou pelo `Content-Type` declarado), e guardadas no banco, nunca em caminho de disco escolhido pelo cliente.
- Downloads (relatórios em PDF e Excel, documento da nota e foto da movimentação) saem com `Content-Disposition` cujo nome é gerado pelo servidor, entre aspas e também em `filename*` UTF-8, além de `X-Content-Type-Options: nosniff` e `Cache-Control: no-store`, para o navegador não reinterpretar o tipo do arquivo nem guardá-lo em cache. Os relatórios são baixados como anexo; o documento e a foto, exibidos na tela.
- Sessão por cookie e proteção CSRF:
  - Os dois logins (Google e local) gravam o JWT no cookie `token` (`HttpOnly`) e emitem o cookie `XSRF-TOKEN`. O `GET /api/auth/me` autenticado também emite o `XSRF-TOKEN`, para restaurar a sessão numa aba nova.
  - Uma requisição que altera dados e se autentica só pelo cookie precisa enviar o cabeçalho `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN`. Sem ele, ou com outro valor, a resposta é 403. Chamadas com `Authorization: Bearer` não são afetadas.
  - O `XSRF-TOKEN` é o único cookie sem `HttpOnly`, porque o frontend precisa lê-lo. Ele não autentica ninguém sozinho, é trocado a cada login e só é emitido para quem está autenticado ou acabou de fazer login.
  - O cookie `token` é `SameSite=Strict`: o navegador não o envia em requisições vindas de outro site. O `XSRF-TOKEN` continua `SameSite=Lax`. Em produção, os dois são `Secure`.
  - Só o cookie `token` autentica. O nome antigo `jwt_token` não é mais aceito.
- Duração e encerramento da sessão:
  - A sessão da COZINHA dura 12 horas, e a dos demais perfis, 24 horas. O cookie `token` dura o mesmo que o token.
  - O logout encerra só a sessão do aparelho que saiu. Outros aparelhos logados na mesma conta continuam.
  - Redefinir ou remover a senha, desativar a conta ou mudar o perfil encerra todas as sessões do usuário, em todos os aparelhos.
- Alterações do ADMIN em outras contas:
  - Desativar a conta e remover a senha tiram o acesso de alguém, então exigem `confirmacao=true`. Sem isso, a resposta é 400 e nada muda.
  - O dono da conta recebe um e-mail quando o perfil muda, quando a conta é desativada e quando a senha é removida ou redefinida. Se o e-mail falhar, a alteração continua valendo e a falha fica no log.
- Trilha de auditoria: as ações do ADMIN sobre contas e os logins (sucesso, falha e bloqueio) ficam numa tabela que o banco não deixa alterar nem apagar, só com IDs, consultável pelo ADMIN em `GET /api/auditoria`. Uma conta encerrada é anonimizada (nome e e-mail trocados), sem perder o histórico de estoque. Detalhes em [docs/POLITICA_DADOS.md](docs/POLITICA_DADOS.md).
- Segredos só por variáveis de ambiente, sem valor padrão no código: sem `JWT_SECRET` ou `DB_PASSWORD` o backend não sobe. Tokens, senhas e `id_token` nunca vão para os logs, e os e-mails aparecem mascarados (`m***@ifpe.edu.br`).
- Em produção, o Swagger fica desligado e as portas do backend e do frontend ficam restritas à própria VM, atrás do Nginx com TLS.
- A política de segurança e o canal de reporte de vulnerabilidades estão em [SECURITY.md](SECURITY.md). A modelagem de ameaças está na [Wiki](https://github.com/ifpebj-ti/gestao-refeitorio/wiki).

## CI/CD

Todo pull request para a `main` passa por lint, verificação de tipos, build, testes do backend (unitários e de integração com PostgreSQL real via Testcontainers), SAST com Semgrep, revisão de dependências e scan das imagens com Trivy.

Depois do merge, as imagens vão para o GHCR, e o Release Please calcula a versão (SemVer) a partir dos Conventional Commits. Cada release assina as imagens com Cosign, gera os SBOMs e faz o deploy em produção, com health check e rollback automático.

Os detalhes estão em [docs/CI_CD.md](docs/CI_CD.md). O histórico de versões está no [CHANGELOG.md](CHANGELOG.md).

## Documentação

- [Wiki do repositório](https://github.com/ifpebj-ti/gestao-refeitorio/wiki): Documento de Visão, Arquitetura e Modelagem de Ameaças.
- [Protótipo no Figma](https://www.figma.com/design/4ndEJajgHfDGwRlFqvI7so/Gest%C3%A3o-Refeit%C3%B3rio---Esbo%C3%A7o-Baixa-Fidelidade?node-id=0-1&t=lGlpIrKxmdAmCb68-1): esboço de baixa fidelidade das telas do sistema.
- Acompanhamento do projeto:
  - [Board no GitHub Projects](https://github.com/orgs/ifpebj-ti/projects/44): backlog, sprints e andamento das issues;
  - [Slides das sprints (Canva)](https://canva.link/ustmtgp8jaz1lkr): apresentações de acompanhamento (Sprint Report).
- [docs/adr/](docs/adr/README.md): registros de decisões arquiteturais (ADRs).
- [docs/Analise-de-Concorrencia.md](docs/Analise-de-Concorrencia.md): análise comparativa de soluções de mercado e diferenciais do sistema.
- [docs/Guia-de-Testes-de-Usuario.md](docs/Guia-de-Testes-de-Usuario.md): roteiro e cenários de validação funcional com usuários.
- [GUIA_EXECUCAO.md](GUIA_EXECUCAO.md): execução, configuração, testes e solução de problemas.
- [docs/CI_CD.md](docs/CI_CD.md): esteira, releases, deploy e rollback.
- [docs/QUALIDADE_CODIGO.md](docs/QUALIDADE_CODIGO.md): evidência das notas de Maintainability e Reliability do GitHub Code Quality.
- [docs/TESTES.md](docs/TESTES.md): testes automatizados, relatório de cobertura (JaCoCo) e gate de 90% de linhas e 95% de branches no backend.
- [docs/TESTES_CARGA.md](docs/TESTES_CARGA.md): testes de carga com k6, resultados e análise de desempenho.
- [docs/MODELAGEM_DADOS.md](docs/MODELAGEM_DADOS.md): modelo de dados.
- [docs/POLITICA_DADOS.md](docs/POLITICA_DADOS.md): dados pessoais guardados, trilha de auditoria e anonimização de contas (LGPD).
- [docs/BACKUP_POSTGRES.md](docs/BACKUP_POSTGRES.md): backup e restauração do banco.
- [docs/OBSERVABILIDADE.md](docs/OBSERVABILIDADE.md): logs, traces e métricas com OpenTelemetry e LGTM.
- [docs/LOGS_EXTERNOS_OCI.md](docs/LOGS_EXTERNOS_OCI.md): envio e retenção protegida dos logs de produção no OCI Object Storage.
- [SECURITY.md](SECURITY.md): política de segurança.
- [Infraestrutura de Produção](docs/INFRAESTRUTURA_PRODUCAO.md) — ambiente OCI, Portainer e componentes operacionais.
- [Observabilidade](docs/OBSERVABILIDADE.md) — OpenTelemetry, Grafana, Loki, Tempo e Mimir.
- [CI/CD](docs/CI_CD.md) — pipelines de integração, segurança e deploy.

## Equipe

| Nome | Papel | GitHub |
|---|---|---|
| Ismaylla | Backend | [@Ismaylla](https://github.com/Ismaylla) |
| Raphaela Samille | Frontend | [@imsamille](https://github.com/imsamille) |
| Kauanne Cavalcante | Infraestrutura e DevSecOps | [@KauanneC](https://github.com/KauanneC) |

## Licença

Distribuído sob a licença Apache 2.0. Veja [LICENSE](LICENSE).
