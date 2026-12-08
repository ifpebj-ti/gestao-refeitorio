# Guia de Execução, Configuração e Operação

Este guia cobre como configurar, rodar e testar o projeto localmente (Windows/Docker Desktop),
e a diferença entre o ambiente de desenvolvimento e produção. Baseado nos arquivos reais do
repositório: `backend/Dockerfile`, `frontend/Dockerfile`, `docker-compose.yml`,
`docker-compose.override.yml`, `docker-compose.prod.yml`, `.env.example` e `backend/pom.xml`.

> Para arquitetura de código, camadas do backend e convenções, ver o `README.md` e os ADRs em
> `docs/adr/`. Este guia é só sobre **rodar** o projeto, não sobre como o código é organizado.

## 1. Pré-requisitos

| Ferramenta | Versão | Obrigatório para |
|---|---|---|
| **Docker Desktop** | qualquer recente, com o motor Linux (WSL2 no Windows) | Rodar tudo via `docker compose`, e os testes de integração (Testcontainers) |
| **Java** | 21 (`java.version` no `pom.xml`) | Rodar o backend fora do Docker |
| **Maven** | 3.9+ | Compilar/rodar o backend fora do Docker |
| **Node.js** | 20 (mesma versão da imagem `node:20-alpine` do `frontend/Dockerfile`) | Rodar o frontend fora do Docker |

**Sobre o Maven:** este projeto **não tem `mvnw` (Maven Wrapper)** hoje — só o `pom.xml`. Isso
significa duas coisas:
- Se você tem Maven instalado (`mvn -version` funciona no terminal), pode rodar tudo direto:
  `mvn -pl backend test`, `mvn -pl backend spring-boot:run`, etc.
- Se **não tem** Maven instalado localmente, dá pra rodar qualquer comando Maven dentro de um
  container, usando a mesma imagem que o `backend/Dockerfile` usa pra build
  (`maven:3.9-eclipse-temurin-21`) — ver seção 5. Adicionar um `mvnw` ao projeto resolveria isso
  de vez, mas está fora do escopo deste guia.

## 2. Configurar o `.env`

Todas as credenciais e parâmetros de ambiente (senha do banco, segredo do JWT, credenciais OAuth
do Google, URL da API pro frontend) ficam num `.env` na raiz — **nunca commitado** (é só o
`.env.example` que fica versionado).

```powershell
cp .env.example .env
```

Depois, edite o `.env` e ajuste:

| Variável | O que é | Precisa mudar? |
|---|---|---|
| `DB_NAME`, `DB_USER` | Nome do banco e usuário do Postgres | Não, salvo preferência |
| `DB_PASSWORD` | Senha do Postgres | **Sim** — troque o valor de exemplo. É obrigatória: o backend não tem senha padrão e **não sobe** sem ela (#509) |
| `JWT_SECRET` | Segredo usado pra assinar os JWTs próprios da aplicação | **Sim** — mínimo 32 caracteres. Em qualquer profile, o backend **não sobe** se a variável faltar (#509); com o profile `prod`, também não sobe se ela estiver vazia ou for mais curta que isso |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | Credenciais OAuth2 do Google (login via Google; o login com e-mail e senha não depende delas, ver ADR 0001) | **Sim** — sem isso o login não valida o `id_token` de verdade. Cria em https://console.cloud.google.com/apis/credentials |
| `NEXT_PUBLIC_API_URL` | URL que o frontend usa pra chamar o backend | Não, em dev local (já aponta pro `localhost:8080/api`) |
| `APP_URL_FRONTEND` | Origem do frontend que o backend aceita no CORS (várias separadas por vírgula, ex: `http://localhost:3000,http://136.248.103.235:3000`) | Não, em dev local. **Sim, no servidor** — tem que ser exatamente o endereço que aparece na barra do navegador ao abrir o front (esquema + host + porta, sem barra no final), senão o navegador bloqueia todas as chamadas à API |
| `MAIL_HOST`, `MAIL_PORT` | Servidor SMTP usado pra enviar e-mails (porta padrão 587, com STARTTLS) | Não, em dev local (o override usa o Mailpit). **Sim, no servidor**, quando o SMTP de produção for definido |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | Credenciais do SMTP (no Gmail, uma senha de app, não a senha da conta) | Só no servidor. Nunca no `.env.example` |
| `MAIL_FROM` | Endereço de remetente dos e-mails do sistema | Só no servidor |
| `APP_URL_LOGIN` | Link da tela de login enviado no e-mail de convite quando o ADMIN cadastra um usuário. É um endereço só, diferente de `APP_URL_FRONTEND`, que é uma lista de origens do CORS | Não, em dev local (padrão `http://localhost:3000/login`). **Sim, no servidor**: `https://gestao-refeitorio-ifpe.duckdns.org/login` |
| `ALERTA_EMAIL_HABILITADO` | Liga o envio diário dos alertas de estoque baixo (06:05) e validade (06:00, horário de Brasília) para as nutricionistas ativas. Com `false`, os jobs só registram no log | Padrão `false`. Ligar no servidor só depois de o SMTP de produção estar configurado |
| `ADMIN_INICIAL_EMAIL` / `ADMIN_INICIAL_NOME` | Primeiro ADMIN, criado ao subir **só se não existir nenhum ADMIN ativo** (ver "Primeiro ADMIN" abaixo). Depois disso, mudar o valor não tem efeito | **Sim**: em dev, o seu próprio e-mail Google; no servidor, o e-mail Google institucional do ADMIN responsável, definido **antes** do deploy que traz a #207 |

O frontend tem seu próprio arquivo de exemplo separado:

```powershell
cp frontend/.env.local.example frontend/.env.local
```

## 3. Subir tudo com Docker Compose (dev)

```powershell
docker compose up --build
```

O que acontece: o Compose carrega `docker-compose.yml` (definição dos serviços) **e**
automaticamente `docker-compose.override.yml` (não precisa passar `-f`, o Docker Compose sempre
mescla esse arquivo por convenção de nome). O override é só pra dev — ele expõe as portas pro seu
host:

- Backend: `http://localhost:8080` (Swagger em `/swagger-ui.html`, health check em
  `/actuator/health`)
- Frontend: `http://localhost:3000`
- Postgres: `localhost:5432` (útil pra conectar com um client de banco tipo DBeaver/pgAdmin)
- Mailpit: `http://localhost:8025` (ver abaixo)

### Ver os e-mails em dev (Mailpit)

Em dev, o override sobe o [Mailpit](https://mailpit.axllent.org/), um servidor SMTP de teste: todo
e-mail que o backend envia (convite, alertas) é capturado por ele e
**não sai pra internet**. Pra ver as mensagens, abra `http://localhost:8025`. As variáveis `MAIL_*`
do `.env` são ignoradas em dev, porque o override aponta o backend pro Mailpit.

O Mailpit fica só no `docker-compose.override.yml`, então não vai pro servidor: o deploy usa
`docker-compose.yml` + `docker-compose.prod.yml`, sem o override.

Pra testar os alertas de estoque baixo e validade sem esperar o horário dos jobs:

1. No `.env`, defina `ALERTA_EMAIL_HABILITADO=true` e garanta que existe uma nutricionista ativa cadastrada.
2. Deixe algum produto em alerta: uma `quantidadeMinima` maior que o saldo, ou uma entrada com validade
   entre hoje e daqui a 3 dias.
3. Mude temporariamente o `cron` do `AlertaEstoqueBaixoJob`/`AlertaValidadeJob` pra alguns minutos à
   frente (**não commite essa mudança**) e suba com `docker compose up --build`.
4. Confira o e-mail em `http://localhost:8025`.

### Primeiro ADMIN (#207)

Ao subir, o backend verifica se existe algum usuário ADMIN ativo. Se **não existir**, ele cria o
ADMIN com `ADMIN_INICIAL_EMAIL`/`ADMIN_INICIAL_NOME` (ou promove e reativa esse e-mail, se ele já
estiver cadastrado com outro perfil) e envia o e-mail de convite. A partir daí, esse ADMIN entra
com Google e cadastra os outros usuários pela tela de administração. Se **já existir** um ADMIN
ativo, nada acontece: os próximos deploys não mexem em nenhum usuário.

Sem a variável (ou com um e-mail inválido), a aplicação sobe normalmente e registra um `WARN`
no log; é só definir a variável e reiniciar o backend. Se o envio do convite falhar, o ADMIN é
criado mesmo assim (fica um `ERROR` no log) e entra direto pela tela de login.

A migration `V24` apaga os usuários de teste semeados pela `V18` que não têm movimentações nem
notas vinculadas. Num banco local antigo, isso remove esses usuários: defina o **seu** e-mail em
`ADMIN_INICIAL_EMAIL` no `.env` antes de subir, para você virar o ADMIN local. No servidor, a
variável precisa estar no `/opt/gestao-refeitorio/.env` **antes** do deploy; sem ela, o sistema
fica sem ADMIN até ela ser definida e o backend reiniciado.

### Login com e-mail e senha (#365, #366, #367)

`POST /api/auth/local` funciona em todos os ambientes para usuários que têm senha local (hash BCrypt
em `usuarios.senha_hash`); quem não tem senha só entra pelo Google. E-mail ou senha errados dão 401
genérico, e 5 erros seguidos bloqueiam aquele e-mail por 15 minutos (429). O bloqueio fica em
memória: zera quando o backend reinicia ou quando o ADMIN redefine a senha daquele usuário.

Para testar localmente:

1. No `.env`, defina o ADMIN local (senha com 12 ou mais caracteres) e suba o sistema:
   ```dotenv
   ADMIN_LOCAL_EMAIL=admin.local@exemplo.com
   ADMIN_LOCAL_NOME=Administrador local
   ADMIN_LOCAL_SENHA=<senha-com-12-ou-mais-caracteres>
   ```
   Na subida, o log mostra `ADMIN local criado`. Se o e-mail já existir com senha, nada muda:
   reiniciar nunca sobrescreve uma senha trocada depois.
2. Faça login como o ADMIN local e guarde o token:
   ```powershell
   $admin = (Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/local `
     -ContentType "application/json" `
     -Body '{"email":"admin.local@exemplo.com","senha":"<senha-do-admin>"}').token
   ```
3. Defina a senha de outro usuário já cadastrado (o `id` vem de `GET /api/usuarios`):
   ```powershell
   Invoke-RestMethod -Method Put -Uri http://localhost:8080/api/usuarios/<id>/senha `
     -Headers @{ Authorization = "Bearer $admin" } -ContentType "application/json" `
     -Body '{"senha":"<senha-com-12-ou-mais-caracteres>"}'
   ```
   Para remover a senha (o usuário volta a entrar só pelo Google), use `-Method Delete` na mesma
   URL, sem corpo.
4. Esse usuário passa a entrar com `POST /api/auth/local` e a usar o token em
   `Authorization: Bearer <token>`.

Nunca coloque senhas reais no `.env.example`, em issues ou em PRs: no servidor, as variáveis
`ADMIN_LOCAL_*` ficam só no `/opt/gestao-refeitorio/.env`.

O `backend` só sobe depois que o `db` responde saudável (`depends_on: condition: service_healthy`
no `docker-compose.yml`), então não tem corrida entre a migration do Flyway e o banco ainda não
estar pronto.

Pra parar tudo: `docker compose down` (os dados do Postgres persistem no volume `db_data`; use
`docker compose down -v` se quiser apagar o banco também).

## 4. Rodar só o backend localmente (banco em Docker)

Às vezes você quer rodar o backend direto pela IDE (debug, hot reload) mas ainda usar um Postgres
de verdade em vez de mockar tudo. Pra isso:

**4.1. Suba só o banco:**

```powershell
docker compose up -d db
```

Isso também carrega o `docker-compose.override.yml` automaticamente, então o Postgres fica
exposto em `localhost:5432` com as credenciais do seu `.env`.

**4.2. Rode o backend apontando pro Postgres do Docker:**

O `application.yml` já tem padrões para o endereço do banco (`localhost:5432`, banco
`estoque_cozinha`, usuário `postgres`), mas **não** para a senha do banco nem para o segredo do JWT
(#509): sem essas duas variáveis o backend não sobe. Exporte as variáveis antes, com os mesmos valores
do `.env`:

```powershell
$env:DB_PASSWORD = "sua-senha-do-.env"
$env:JWT_SECRET = "seu-segredo-do-.env"
$env:GOOGLE_CLIENT_ID = "seu-client-id-do-.env"
cd backend
mvn spring-boot:run
```

(Ou configure essas variáveis de ambiente na sua IDE — IntelliJ/VS Code permitem isso na run
configuration, sem precisar exportar no terminal toda vez.)

O Flyway roda as migrations automaticamente na subida, contra esse mesmo Postgres do Docker.

## 5. Diferença entre dev e produção

Os três arquivos de Compose não têm todos o mesmo papel:

| Arquivo | Carregado automaticamente? | Papel |
|---|---|---|
| `docker-compose.yml` | Sim (é o arquivo base) | Define os 3 serviços (`db`, `backend`, `frontend`), variáveis de ambiente vindas do `.env`, dependências entre serviços. **Não expõe portas** — isso fica pros arquivos de cima. |
| `docker-compose.override.yml` | **Sim, sozinho** — é o comportamento padrão do Docker Compose quando você roda só `docker compose up` | Publica as portas pro host (`5432`, `8080`, `3000`), pra facilitar acesso local em dev. |
| `docker-compose.prod.yml` | **Não** — só entra se você citar explicitamente com `-f` | `restart: unless-stopped` nos serviços, `SPRING_PROFILES_ACTIVE: prod` no backend, `NODE_ENV: production` no frontend, e republica as portas (já que ao usar `-f` explícito o override deixa de entrar sozinho). |

Rodar em modo produção (local ou num servidor):

```powershell
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

Note que aqui você lista **só** o base + o prod — o `docker-compose.override.yml` fica de fora
porque passou a usar `-f` explicitamente (o carregamento automático do override só vale quando
você não especifica nenhum `-f`). Por isso o `docker-compose.prod.yml` republica as portas: sem
isso, os serviços não teriam nenhuma porta exposta.

## 6. Rodar os testes do backend

```powershell
mvn -pl backend test
```

**Pré-requisito importante: o Docker Desktop precisa estar rodando**, mesmo que você não use
`docker compose` pra nada. Os testes de integração (`*IntegrationTest`, `*RepositoryTest`) usam
[Testcontainers](https://testcontainers.com/): cada classe sobe um container `postgres:16-alpine`
de verdade, roda as migrations do Flyway nele, e só depois executa os testes — não usa H2 nem
banco em memória. Se o Docker não estiver acessível, esses testes falham na subida do container,
não por bug no código.

**Se você não tem Maven instalado localmente** (ver seção 1), rode dentro de um container Maven,
montando o socket do Docker pra que o Testcontainers consiga subir o Postgres a partir de dentro
desse container:

```powershell
docker run --rm `
  -v /var/run/docker.sock:/var/run/docker.sock `
  -v "${PWD}/backend:/app" `
  -w /app `
  maven:3.9-eclipse-temurin-21 `
  mvn -B test
```

Isso funciona sem variáveis extras na maioria dos casos. Se der problema de rede entre o
container do Maven e o container do Postgres que o Testcontainers cria (ver seção 7), adicione:

```powershell
docker run --rm `
  -v /var/run/docker.sock:/var/run/docker.sock `
  -e TESTCONTAINERS_RYUK_DISABLED=true `
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal `
  -v "${PWD}/backend:/app" `
  -w /app `
  maven:3.9-eclipse-temurin-21 `
  mvn -B test
```

## 7. Troubleshooting (Windows)

**O backend não sobe: `Migration checksum mismatch for migration version 4`**
O banco local foi criado entre 25/09 e a correção da #547, com uma versão da `V4` que foi alterada depois
de aplicada. A `V4` voltou ao conteúdo original, o mesmo de produção, e a `V37` faz a troca dos IDs. Em dev,
recrie o banco com `docker compose down -v` seguido de `docker compose up -d`. Isso apaga os dados locais.
Nunca rode `flyway repair` nem altere o checksum no banco de produção.

**`mvn` trava ou não é reconhecido**
Maven não está instalado / não está no `PATH`. Confirme com `Get-Command mvn` no PowerShell — se
não retornar nada, use o caminho via Docker da seção 6, ou instale o Maven e adicione ao `PATH`.

**`docker version` ou `docker ps` travam sem responder**
O Docker Desktop está com o daemon travado (acontece principalmente depois de matar processos do
Docker à força). Solução: encerrar todos os processos do Docker Desktop e reabrir:
```powershell
Stop-Process -Name "docker","com.docker.build","com.docker.backend","Docker Desktop" -Force -ErrorAction SilentlyContinue
Start-Process "C:\Program Files\Docker\Docker\Docker Desktop.exe"
```
Espere o ícone da bandeja ficar "Engine running" antes de tentar de novo.

**Testcontainers: `exec format error` ao subir o `postgres:16-alpine`**
A imagem ficou corrompida/incompleta no cache local (comum se um pull anterior foi interrompido,
por exemplo ao reiniciar o Docker Desktop no meio de um download). Remova a imagem e deixe baixar
de novo:
```powershell
docker rmi postgres:16-alpine
```

**Testcontainers: `Could not connect to Ryuk at 172.17.0.1:...`**
Só acontece quando você roda o Maven **dentro** de um container (fallback da seção 6, sem Maven
local) — é uma limitação de rede do Docker Desktop pra containers "irmãos" tentarem se conectar
entre si. Contorno: adicionar `-e TESTCONTAINERS_RYUK_DISABLED=true` e
`-e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal` no `docker run` (exemplo completo na seção
6). Isso não acontece quando você tem Maven instalado localmente e roda `mvn -pl backend test`
direto, sem Docker aninhado.

**`docker run -v` com paths errados/misturados (Git Bash)**
No Git Bash (MSYS), argumentos que parecem paths Unix (`/var/run/docker.sock`, `-w /app`) às
vezes são "traduzidos" automaticamente pra paths do Windows, quebrando o comando. Prefixe o
comando com `MSYS_NO_PATHCONV=1` pra desligar essa conversão automática, e use paths absolutos do
Windows (`D:/pasta/backend`) pros volumes que precisam apontar pro host.

**Porta já em uso (`5432`, `8080` ou `3000`)**
Outro processo (um Postgres instalado localmente, outro projeto, etc.) já está usando a porta.
Pare o outro processo ou pare o compose (`docker compose down`) antes de subir de novo — os três
arquivos de Compose sempre tentam publicar essas mesmas portas.

**Login via Google não funciona mesmo com tudo rodando**
Confira se `GOOGLE_CLIENT_ID` no `.env` está preenchido com um Client ID real (não vazio) — sem
isso, o backend nunca consegue validar o `id_token` contra a audiência esperada, e todo login
retorna 401.
