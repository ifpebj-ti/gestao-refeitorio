# Política de dados pessoais, auditoria e anonimização de contas

Este documento explica quais dados pessoais o sistema guarda, como as ações administrativas e de login ficam registradas e como uma conta encerrada é anonimizada, de acordo com a LGPD.

## 1. Dados pessoais guardados

| Dado | Onde | Para quê |
|---|---|---|
| Nome e e-mail | `usuarios` | Identificar quem acessa o sistema e enviar convites, senhas e alertas. |
| Perfil e provedor de acesso | `usuarios` | Decidir o que cada pessoa pode fazer e por onde ela entra (Google ou senha). |
| Hash da senha (conta local) | `usuarios.senha_hash` | Conferir a senha no login. A senha em texto nunca é guardada. |
| Quem registrou cada movimentação, nota e cardápio | `movimentacoes`, `notas`, `cardapio_semanal` | Rastrear o estoque, uma exigência do controle da cozinha. |
| Trilha de auditoria | `auditoria` | Saber quem fez cada ação administrativa e de login. Guarda só IDs, nunca nome nem e-mail. |

## 2. Trilha de auditoria

Cada registro da trilha guarda quando aconteceu, a ação, o ator, o tipo e o ID do alvo e um detalhe curto. O ator é o ID de quem fez a ação. O detalhe nunca leva dado pessoal; por exemplo, "perfil COZINHA para NUTRICIONISTA" ou "nome alterado", sem o nome.

Ações registradas:

| Ação | Quando |
|---|---|
| `USUARIO_CADASTRADO`, `USUARIO_EDITADO`, `USUARIO_DESATIVADO`, `USUARIO_REATIVADO`, `USUARIO_ANONIMIZADO` | O ADMIN altera uma conta. |
| `CONVITE_REENVIADO`, `SENHA_REDEFINIDA`, `SENHA_REMOVIDA` | O ADMIN reenvia o convite ou mexe na senha de uma conta local. |
| `LOGIN_SUCESSO` | Login pelo Google ou com senha. O próprio usuário é o ator. |
| `LOGIN_FALHA`, `LOGIN_BLOQUEADO` | Login recusado ou bloqueado por tentativas erradas de uma conta que existe. Sem ator, porque ninguém está autenticado. Tentativas com e-mails que não existem ficam só no log, para a trilha não crescer com ataques. |

Regras da trilha:

- **Só inclusão:** o banco recusa `UPDATE` e `DELETE` na tabela `auditoria`, com um trigger, mesmo para o usuário da aplicação.
- **Mesma transação da ação:** se a operação falhar, o registro dela também é desfeito. A exceção é a falha de login, que é gravada numa transação própria para ficar mesmo com o login recusado.
- **Consulta só pelo ADMIN:** `GET /api/auditoria`, paginada (20 por página por padrão, no máximo 100), do mais recente para o mais antigo, com os filtros opcionais `dataInicio`, `dataFim`, `acao`, `atorId` e `alvoId`. A resposta mostra o nome atual do ator e do alvo, lido na hora da consulta.
- **Retenção:** a trilha é guardada enquanto o sistema estiver em uso, porque ela é a prova de quem alterou o quê. Como ela não guarda nome nem e-mail, uma conta anonimizada deixa de ser identificável também na trilha.

## 3. Anonimização de contas

Uma conta não é apagada, porque movimentações, notas e cardápios continuam ligados a ela e o histórico de estoque não pode perder o responsável. Quando a pessoa deixa de usar o sistema e pede a remoção dos seus dados, o ADMIN:

1. desativa a conta (`PATCH /api/usuarios/{id}/desativar?confirmacao=true`);
2. anonimiza a conta (`POST /api/usuarios/{id}/anonimizar`).

A anonimização:

- troca o nome por "Usuário anonimizado";
- troca o e-mail por `anonimizado-<id>@anonimizado.invalid`, um domínio que nunca recebe e-mail, e libera o e-mail original para um cadastro novo;
- apaga a senha e encerra todas as sessões;
- mantém o mesmo ID, então o histórico de estoque continua íntegro e passa a mostrar "Usuário anonimizado" como responsável;
- é registrada na trilha como `USUARIO_ANONIMIZADO`.

Regras:

- só vale para conta desativada: uma conta ativa responde 409;
- **não tem volta:** uma conta anonimizada não pode ser anonimizada de novo, reativada, editada, nem receber convite ou senha (409);
- o log da aplicação registra a anonimização só pelo ID da conta.

## 4. Onde os dados antigos ainda podem estar

- **Backups do banco:** os dumps locais são apagados depois de 7 dias (`BACKUP_RETENCAO_DIAS`), e os do bucket depois de 30 dias (ver [BACKUP_POSTGRES.md](BACKUP_POSTGRES.md)). Depois desses prazos, nenhum backup tem mais o nome e o e-mail originais.
- **Logs da aplicação:** desde a #509, o e-mail aparece nos logs só mascarado (`m***@ifpe.edu.br`). Logs gravados antes disso podem ter o e-mail completo. Eles seguem a retenção do Loki/Grafana descrita em [OBSERVABILIDADE.md](OBSERVABILIDADE.md).
