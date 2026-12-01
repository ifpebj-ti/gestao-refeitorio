# Nginx, proxy reverso e WAF em produção

Este documento descreve a configuração versionada do proxy público do Gestão Refeitório. Os arquivos
em [`infra/nginx`](../infra/nginx) correspondem aos arquivos próprios montados no container em
produção. A configuração base do Nginx e do OWASP CRS pertence à imagem imutável, fixada por digest
no Compose.

## Arquitetura e roteamento

O container `proxy` publica as portas `80` e `443` da VM e participa da rede Docker externa
`gestao-refeitorio_default`, a mesma rede dos containers da aplicação.

| Entrada pública | Destino interno | Controle principal |
|---|---|---|
| `http://gestao-refeitorio-ifpe.duckdns.org/*` | redirecionamento para HTTPS | HTTP 301 |
| `https://gestao-refeitorio-ifpe.duckdns.org/` | `frontend:3000` | 20 req/s, burst 40 |
| `https://gestao-refeitorio-ifpe.duckdns.org/api/` | `backend:8080` | 10 req/s, burst 20 |
| `https://gestao-refeitorio-ifpe.duckdns.org/api/auth/local` | `backend:8080` | 5 req/min, burst 4 |
| `https://gestao-refeitorio-ifpe.duckdns.org/healthz` | resposta do próprio Nginx | sem access log |

Há dois vhosts adicionais de negação. O `default_server` HTTP encerra com `444` qualquer Host que
não seja o domínio oficial; o `default_server` HTTPS usa `ssl_reject_handshake`, portanto IP direto,
conexão sem SNI e SNI arbitrário não recebem certificado nem conteúdo da aplicação. O redirect HTTP
usa o domínio literal — nunca o valor enviado pelo cliente em `Host`.

O limite do corpo da requisição é `6 MiB`. Os timeouts de cliente, conexão, envio e leitura estão
declarados em `nginx.waf.conf`. O proxy também repassa `Host`, IP de origem e protocolo original,
além de suportar upgrade de conexão usado pelo frontend.

## TLS, certificados e segredos

O HTTPS aceita TLS 1.2 e 1.3. Os certificados são emitidos e renovados pelo Let's Encrypt diretamente
na VM e são montados no container, somente para leitura, a partir de `/etc/letsencrypt`. O diretório
`/var/www/certbot` atende ao desafio ACME.

Certificados, chaves privadas e arquivos `.env` **não pertencem ao repositório**. O `.gitignore`
protege caminhos TLS dentro de `infra/nginx`; os caminhos em `nginx.waf.conf` são apenas referências
aos arquivos existentes na VM.

## WAF, headers e respostas de erro

A imagem oficial `ghcr.io/coreruleset/modsecurity-crs:nginx-alpine` executa o ModSecurity com OWASP CRS, `PARANOIA=1` e
limite de corpo coerente com o Nginx. `modsec-exclusions.conf` remove somente campos específicos de
credenciais da inspeção do CRS; ele não desativa o WAF para rotas completas.

`custom-rules.conf` reserva os IDs `11000-11999` e complementa o CRS com bloqueios explícitos para:

- traversal codificado ou duplamente codificado em path;
- traversal em query string;
- SQLi, XSS e quebra de linha nos headers `Authorization` e `X-XSRF-TOKEN`;
- quebra de linha codificada nos demais headers.

O audit log usa somente as partes `AHZ`: headers e corpos não são persistidos. Regras que examinam
tokens apenas marcam a transação com `nolog`; uma segunda regra bloqueia usando o marcador booleano.
Isso evita que o conector copie o valor casado para o error log. Paths e queries geram evidência com
regra, severidade e rota, sem copiar credenciais. Exceções devem continuar restritas a um campo, ter
justificativa no arquivo e ser cobertas por teste positivo e negativo antes do merge.

O digest da imagem é acompanhado semanalmente pelo Dependabot no diretório `/infra/nginx`; qualquer
atualização deve passar pelo mesmo `nginx -t`, revisão e procedimento de implantação deste guia.

O Nginx é a fonte única dos headers de segurança de borda, incluindo HSTS, CSP, proteção contra
MIME sniffing e framing, Referrer Policy e Permissions Policy.

Headers equivalentes vindos do Next.js ou Spring são removidos com `proxy_hide_header`, evitando
duplicidade em frontend, API, redirects e erros. A CSP ainda contém `unsafe-inline` somente para os
scripts de bootstrap/hidratação e estilos gerados pelo Next.js; as demais fontes são explicitamente
limitadas. A remoção dessa exceção depende da adoção de nonce por requisição no frontend.

Erros produzidos pelo Nginx usam `errors/generic.json`. O arquivo não contém nome ou versão de
Nginx, Tomcat, classes Java ou stack trace. No backend, o profile `prod` também desabilita a página
whitelabel e a inclusão de exceção, mensagem técnica, binding errors e stack trace.

## Validação automatizada

O job `Security / Application` executa:

```bash
bash scripts/tests/nginx-config-test.sh
```

O teste verifica os controles obrigatórios, procura material de chave privada e executa `nginx -t`
na mesma imagem fixada no Compose. Um certificado efêmero é criado apenas no diretório temporário do
runner e removido ao final.

O teste comportamental também sobe o proxy isoladamente e comprova:

```bash
bash scripts/tests/nginx-security-test.sh
```

- recusa de Host, IP e SNI arbitrários;
- presença única dos headers de segurança;
- bloqueio de payloads em path, query e headers customizados;
- passagem de requisições legítimas equivalentes;
- ausência de tokens no log e de banners em erros 5xx.

Após cada deploy, `production-security-smoke-test.sh` repete verificações não destrutivas contra a
URL pública. Falha crítica encerra o job e o relatório `production-security-smoke-report` é guardado
por 30 dias. Para execução manual:

```bash
bash scripts/tests/production-security-smoke-test.sh \
  https://gestao-refeitorio-ifpe.duckdns.org \
  production-security-smoke-report.txt
```

Linhas `[OK]` representam controles confirmados; a primeira linha `[FALHA]` identifica o gate que
impediu a conclusão. O teste não autentica, não cria registros e não altera dados de produção.

## Comparação com a configuração ativa

Antes de aplicar uma mudança, compare cada arquivo próprio com a VM:

```bash
cd /opt/gestao-refeitorio
sudo diff -u /opt/gestao-refeitorio-proxy/nginx.waf.conf nginx/nginx.waf.conf || true
sudo diff -u /opt/gestao-refeitorio-proxy/modsec-exclusions.conf nginx/modsec-exclusions.conf || true
sudo diff -u /opt/gestao-refeitorio-proxy/custom-rules.conf nginx/custom-rules.conf || true
sudo diff -u /opt/gestao-refeitorio-proxy/docker-compose.yml nginx/docker-compose.yml || true
```

Diferenças esperadas na primeira aplicação desta versão são a fixação da imagem por digest, o nome
em inglês do arquivo de exclusões e a explicitação dos parâmetros TLS e de timeout.

## Aplicação na VM

O CD copia o candidato para `/opt/gestao-refeitorio/nginx` e, depois de atualizar a aplicação,
executa `scripts/deploy-proxy.sh` com `sudo -n`. O script valida o candidato sem alterar a borda ativa,
salva os arquivos atuais em `/opt/gestao-refeitorio-proxy-backups/<timestamp>`, instala todos os
arquivos versionados, recria somente o serviço `proxy` e verifica o Nginx e o `/healthz` HTTPS. Se
qualquer etapa falhar, a configuração anterior é restaurada automaticamente.

Para repetir manualmente a mesma operação:

```bash
sudo bash /opt/gestao-refeitorio/deploy-proxy.sh \
  /opt/gestao-refeitorio/nginx \
  /opt/gestao-refeitorio-proxy
```

Depois dessa etapa, o CD executa o smoke test externo, que exige uma única ocorrência de cada header
de segurança e confirma também Host/SNI, portas internas, WAF, cookie e rotas administrativas.

## Rollback

Falhas detectadas pelo script restauram o proxy automaticamente. Se uma verificação posterior exigir
rollback manual, use o backup indicado no log:

```bash
backup_dir=/opt/gestao-refeitorio-proxy-backups/<timestamp>

sudo install -m 640 "$backup_dir/docker-compose.yml" /opt/gestao-refeitorio-proxy/docker-compose.yml
sudo install -m 640 "$backup_dir/nginx.waf.conf" /opt/gestao-refeitorio-proxy/nginx.waf.conf
sudo install -m 640 "$backup_dir/modsec-exclusions.conf" /opt/gestao-refeitorio-proxy/modsec-exclusions.conf
sudo install -m 640 "$backup_dir/custom-rules.conf" /opt/gestao-refeitorio-proxy/custom-rules.conf
sudo install -m 640 "$backup_dir/errors/generic.json" /opt/gestao-refeitorio-proxy/errors/generic.json

cd /opt/gestao-refeitorio-proxy
sudo docker compose config --quiet
sudo docker compose run --rm --no-deps proxy nginx -t
sudo docker compose up -d --force-recreate proxy
sudo docker compose exec proxy nginx -t
curl -fsS http://127.0.0.1/healthz
```

O rollback do proxy é independente do rollback das imagens da aplicação. Nunca remova ou substitua
`/etc/letsencrypt` durante esse procedimento.
