# Infraestrutura de Produção

Este documento descreve os principais componentes utilizados na operação e no gerenciamento do ambiente de produção do Sistema de Gestão de Refeitório do IFPE Campus Belo Jardim.

## 1. Ambiente de Produção

A aplicação é executada em infraestrutura provisionada na Oracle Cloud Infrastructure (OCI), utilizando containers Docker e Docker Compose.

O ambiente de produção contempla, entre outros componentes:

- aplicação frontend;
- aplicação backend;
- banco de dados PostgreSQL;
- proxy reverso Nginx;
- Portainer para gerenciamento operacional dos containers;
- stack de observabilidade LGTM;
- Grafana para consulta e visualização dos dados de observabilidade.

A aplicação e a stack de observabilidade estão hospedadas em máquinas virtuais distintas, comunicando-se por meio da rede privada da infraestrutura.

---

## 2. Portainer

### 2.1 Finalidade

O Portainer está implantado no ambiente de produção e é utilizado como interface de gerenciamento dos containers Docker.

A ferramenta permite à equipe responsável pela infraestrutura:

- acompanhar o estado dos containers;
- visualizar containers em execução;
- consultar logs operacionais;
- acompanhar stacks Docker Compose;
- realizar atualizações controladas das stacks;
- consultar volumes e redes Docker;
- auxiliar na identificação de falhas operacionais.

O Portainer complementa a administração realizada pela linha de comando e não substitui o processo de CI/CD do projeto.

Alterações de aplicação continuam sendo realizadas através do fluxo oficial de versionamento, integração contínua e deploy.

### 2.2 Uso no ambiente

O Portainer é utilizado para administração dos serviços implantados nas VMs do ambiente, permitindo verificar visualmente o estado dos componentes e executar operações administrativas autorizadas.

Entre os serviços gerenciados estão os containers relacionados à aplicação e à infraestrutura de observabilidade.

O acesso ao Portainer é restrito aos responsáveis pela infraestrutura.

Credenciais, tokens, senhas e demais informações sensíveis não são mantidos nesta documentação.

### 2.3 Evidência de funcionamento

A evidência operacional do Portainer deve demonstrar, sem exposição de informações sensíveis:

- painel do Portainer acessível;
- ambiente Docker ativo;
- containers ou stacks em execução;
- estado operacional dos serviços.

<img width="956" height="407" alt="image" src="https://github.com/user-attachments/assets/103ba67c-6046-44f7-804c-3f08b54caf00" />

---

## 3. Grafana

### 3.1 Finalidade

O Grafana está implantado na VM de observabilidade e funciona como interface central para consulta e análise da telemetria da aplicação.

A plataforma integra as fontes de dados da stack LGTM:

- **Loki:** armazenamento e consulta de logs;
- **Grafana:** visualização e exploração dos dados;
- **Tempo:** armazenamento e consulta de traces distribuídos;
- **Mimir:** armazenamento e consulta de métricas.

O backend utiliza OpenTelemetry para enviar logs, métricas e traces para a infraestrutura de observabilidade.

### 3.2 Uso no ambiente

O Grafana permite à equipe:

- consultar logs da aplicação;
- acompanhar métricas de execução;
- analisar traces de requisições;
- investigar erros e incidentes;
- correlacionar logs e traces através do `trace_id`;
- analisar consumo de recursos e comportamento da aplicação.

A observabilidade do backend é identificada pelo serviço:

`gestao-refeitorio`

### 3.3 Controle de acesso

O acesso ao Grafana exige autenticação.

Cada integrante autorizado possui uma conta individual, evitando o compartilhamento de credenciais.

A conta administrativa é destinada exclusivamente às atividades de administração da plataforma.

Os demais usuários recebem permissões compatíveis com a necessidade de consulta e operação.

Nenhuma senha ou credencial de acesso é registrada na documentação do projeto.

### 3.4 Retenção

A stack de observabilidade possui política de retenção de 30 dias:

| Componente | Retenção |
|---|---:|
| Loki | 30 dias |
| Tempo | 30 dias |
| Mimir | 30 dias |

A retenção tem como objetivo permitir análise operacional e investigação de incidentes, ao mesmo tempo em que controla o crescimento do armazenamento utilizado pela stack.

### 3.5 Proteção da infraestrutura

As portas internas utilizadas para ingestão de telemetria não são publicadas em todas as interfaces da VM.

Os serviços são vinculados à interface privada do ambiente:

- Loki: porta `3100`;
- Tempo OTLP/HTTP: porta `4318`;
- Mimir: porta `9009`.

O Grafana acessa Loki, Tempo e Mimir através da rede interna dos containers.

### 3.6 Evidências de funcionamento

As evidências de observabilidade devem demonstrar, sem exposição de informações sensíveis:

- logs da aplicação disponíveis no Loki;
- dados pessoais mascarados nos logs;
- traces disponíveis no Tempo;
- métricas disponíveis no Mimir;
- correlação Loki → Tempo;
- correlação Tempo → Loki;
- tela autenticada do Grafana.

<img width="831" height="403" alt="image" src="https://github.com/user-attachments/assets/630c13a9-54a5-43aa-b956-b3eb1e80d323" />

---

<img width="826" height="404" alt="image" src="https://github.com/user-attachments/assets/d3fe1473-1d5a-4bf2-810b-642e323ec7ed" />

---

<img width="834" height="371" alt="image" src="https://github.com/user-attachments/assets/651062d3-9580-48f8-bca6-39926949f34c" />

---

## 4. Relação com o ambiente de produção

Portainer e Grafana possuem funções distintas no ambiente:

| Ferramenta | Função |
|---|---|
| Portainer | Administração e acompanhamento operacional dos containers e stacks Docker. |
| Grafana | Monitoramento e análise de logs, métricas e traces da aplicação. |

O Portainer apoia a operação da infraestrutura, enquanto o Grafana apoia a observabilidade e a investigação do comportamento da aplicação em produção.

---

## 5. Documentação relacionada

Informações complementares estão disponíveis em:

- `docs/OBSERVABILIDADE.md` — configuração e validação da stack de observabilidade;
- `docs/CI_CD.md` — processo de integração contínua, segurança e deploy;
- documentação de backup e operação disponível em `docs/`.

As credenciais e configurações sensíveis utilizadas no ambiente de produção não fazem parte da documentação versionada.
