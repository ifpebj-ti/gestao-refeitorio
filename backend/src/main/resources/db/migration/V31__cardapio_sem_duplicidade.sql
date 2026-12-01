-- Um cardápio por data e refeição, e cada produto uma vez só por cardápio (#476). Sem isso, um cardápio
-- recadastrado para corrigir o anterior era somado com ele na projeção de consumo.

-- 1. Cardápios repetidos (mesma data e refeição, sem diferenciar maiúsculas e espaços nas pontas):
-- fica o mais recente, porque não existia edição e o recadastro era a forma de corrigir. Nenhuma outra
-- tabela referencia cardapios além de itens_cardapio, então apagar os antigos não perde outro registro.
DELETE FROM itens_cardapio
WHERE cardapio_id IN (
    SELECT id FROM (
        SELECT id, row_number() OVER (
                   PARTITION BY data, lower(trim(refeicao)) ORDER BY criado_em DESC, id DESC) AS ordem
        FROM cardapios
    ) ranqueados
    WHERE ordem > 1
);

DELETE FROM cardapios
WHERE id IN (
    SELECT id FROM (
        SELECT id, row_number() OVER (
                   PARTITION BY data, lower(trim(refeicao)) ORDER BY criado_em DESC, id DESC) AS ordem
        FROM cardapios
    ) ranqueados
    WHERE ordem > 1
);

-- 2. Produto repetido no mesmo cardápio: vira um item só, com as quantidades somadas. A projeção já
-- somava as duas linhas, então o número planejado não muda.
UPDATE itens_cardapio i
SET quantidade_por_pessoa = grupos.total
FROM (
    SELECT cardapio_id, produto_id, sum(quantidade_por_pessoa) AS total, count(*) AS quantidade
    FROM itens_cardapio
    GROUP BY cardapio_id, produto_id
) grupos
WHERE i.cardapio_id = grupos.cardapio_id
  AND i.produto_id = grupos.produto_id
  AND grupos.quantidade > 1;

DELETE FROM itens_cardapio
WHERE id IN (
    SELECT id FROM (
        SELECT id, row_number() OVER (PARTITION BY cardapio_id, produto_id ORDER BY criado_em, id) AS ordem
        FROM itens_cardapio
    ) ranqueados
    WHERE ordem > 1
);

-- 3. Restrições que a aplicação também confere antes de gravar.
CREATE UNIQUE INDEX uk_cardapios_data_refeicao ON cardapios (data, lower(trim(refeicao)));

ALTER TABLE itens_cardapio
    ADD CONSTRAINT uk_itens_cardapio_produto UNIQUE (cardapio_id, produto_id);
