# Testes automatizados e cobertura do backend

## Tipos de teste

- **Unitários** (JUnit 5 + Mockito): isolam os services, jobs e DTOs, com os repositórios mockados. Não sobem o contexto Spring.
- **Integração** (`@SpringBootTest` + MockMvc + Testcontainers): sobem a aplicação inteira contra um PostgreSQL 16 real em container, com as migrations do Flyway. Cobrem os endpoints, a autorização por perfil (401/403), CSRF, CORS e o login. Não usamos H2, porque as migrations dependem de recursos do PostgreSQL.

- **Carga** (k6): tempo de resposta e taxa de erro com vários usuários ao mesmo tempo. Ficam fora do `mvn verify` e
  rodam à parte, em ambiente local; os scripts estão em [tests/k6/](../tests/k6/README.md) e os resultados em
  [TESTES_CARGA.md](TESTES_CARGA.md).

Os testes unitários e de integração rodam juntos no `mvn verify`. Para rodar localmente, o Docker precisa estar aberto (ver [GUIA_EXECUCAO.md](../GUIA_EXECUCAO.md), seção 6).

## Relatório de cobertura (JaCoCo)

```bash
cd backend
mvn verify
```

- O relatório fica em `backend/target/site/jacoco/index.html` (também há `jacoco.xml` e `jacoco.csv`).
- Na CI, cada execução do job de backend publica o relatório como o artefato **`backend-coverage-report`**, disponível por 14 dias na página da execução no GitHub Actions.

## Gate de cobertura

O `jacoco:check` roda na fase `verify` e exige **pelo menos 70% de cobertura de linhas** no backend inteiro. Abaixo disso, o build falha, localmente e na CI. Como a CI roda `mvn clean verify` em todo pull request, nenhum PR que derrube a cobertura abaixo da meta passa.

## O que fica fora da medição

| Item | Por quê |
|---|---|
| `GestaoRefeitorioApplication` | Só contém o `main` que sobe o contexto Spring; não há regra de negócio. |
| Métodos gerados pelo Lombok (getters, setters, construtores) | O `backend/lombok.config` marca esse código com `@Generated`, que o JaCoCo ignora, conforme recomenda a documentação do JaCoCo. |

DTOs, entidades, exceptions e controllers **continuam medidos**.

## Cobertura atual

Medição de **02/12/2026**, após a #509 (762 testes, 0 falhas):

| Pacote | Linhas cobertas | Cobertura |
|---|---|---|
| controller | 157 / 160 | 98,1% |
| service | 1422 / 1447 | 98,3% |
| security | 224 / 238 | 94,1% |
| exception | 121 / 129 | 93,8% |
| job | 36 / 40 | 90,0% |
| dto | 60 / 60 | 100% |
| repository | 82 / 82 | 100% |
| util | 7 / 7 | 100% |
| model e model.enums | 73 / 74 | 98,6% |
| pacote raiz (`FlywayValidateMain`) | 0 / 28 | 0% |
| **Total** | **2182 / 2265** | **96,3%** |

Evolução:

| Momento | Cobertura total |
|---|---|
| Primeira medição, ao configurar o JaCoCo (#360) | 87,9% |
| Após os testes do fluxo de alertas por e-mail e do histórico de movimentações (#361) | 95,0% |
| Após o anexo de documento da nota (#290), com os testes do código novo | 95,0% |
| Após a validação e o cancelamento de nota (#291), incluindo o teste de concorrência | 95,1% |
| Após a consulta de notas por status, remetente e período (#292) | 95,2% |
| Após a emissão de nota local com numeração sequencial (#293), incluindo o teste de emissões simultâneas | 95,4% |
| Após a restauração dos locais de armazenamento e o endpoint de listagem (#473), com o teste da migration V29 | 95,4% |
| Após a sessão por cookie com o cabeçalho `X-XSRF-TOKEN` (#488), com os testes do fluxo real, sem o `csrf()` do Spring Security Test | 95,4% |
| Após o bloqueio do auto-rebaixamento de ADMIN e a reativação de usuário (#471) | 95,4% |
| Após a trava de saldo nas saídas simultâneas (#475), com o teste de concorrência | 95,4% |
| Após a restrição do histórico e das fotos por perfil e posse (#474) | 95,6% |
| Após a padronização das respostas 401 e 403 em JSON UTF-8 (#491) | 95,6% |
| Após a normalização e a unicidade case-insensitive dos e-mails (#468), com o teste da migration V30 | 95,6% |
| Após a unicidade de cardápio e item e a edição e exclusão de cardápio (#476), com o teste da migration V31 | 95,7% |
| Após o provedor de autenticação por conta (#464), com o teste da migration V32 | 95,8% |
| Após a senha inicial gerada e enviada por e-mail para conta local (#462) | 96,5% |
| Após a redefinição de senha gerada pelo sistema e enviada por e-mail (#463) | 96,5% |
| Após o cardápio semanal no backend, com o mural público das TVs (#508) | 96,6% |
| Após a paginação opcional das listagens e o limite de requisições por usuário (#487) | 96,7% |
| Após a revogação de sessões JWT no logout e na troca de senha, perfil ou status (#460) | 96,8% |
| Após o bloqueio de login por e-mail e IP, com limite por conta e aviso ao ADMIN (#507) | 96,8% |
| Após a unicidade de produtos por nome normalizado (#472), com o teste da migration V35 | 96,8% |
| Após os limites de grandeza do cardápio e a projeção com escala fixa (#477) | 96,8% |
| Após o limite de período nas consultas (#478). A queda vem do `FlywayValidateMain` (#538), um ponto de entrada executável ainda sem teste | 95,5% |
| Após os cabeçalhos seguros nos downloads (#492) | 95,5% |
| Após os limites de entrada alinhados às colunas do banco (#486) | 96,0% |
| Após o cookie de sessão `SameSite=Strict` e a remoção do cookie legado `jwt_token` (#461) | 96,0% |
| Após a checagem de perfil antes da validação do corpo (#490) | 96,0% |
| Após a trilha de auditoria e a anonimização de contas (#470) | 96,3% |
| Após a volta da V4 ao conteúdo original e a troca dos IDs dos locais na V37 (#547), com o teste da migration e a checagem do checksum da V4 | 96,3% |
| Após a confirmação obrigatória ao desativar e remover senha e o aviso por e-mail ao dono da conta (#467) | 96,3% |
| Após os segredos sem valor padrão e o mascaramento de e-mail nos logs (#509), com o teste que varre os logs do código | 96,3% |

Na #361, o fluxo de alertas de estoque baixo e de validade (`AlertaEstoqueBaixoJob`, `AlertaValidadeJob` e `NotificacaoEmailServiceImpl`), que não tinha teste nenhum, passou a ter 100% de cobertura de linhas.

Na #290, o anexo de documento da nota (`NotaDocumentoServiceImpl` e a detecção de PDF em `AssinaturaDocumento`) entrou já coberto por testes unitários e de integração, mantendo a cobertura total.
