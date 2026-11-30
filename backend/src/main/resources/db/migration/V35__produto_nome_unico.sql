-- Um produto por nome (#472), sem diferenciar maiúsculas, acentos e espaços repetidos. Produto duplicado
-- divide o saldo e os relatórios do mesmo insumo em duas linhas.

-- 1. Nome de exibição sem espaços nas pontas nem repetidos (o mesmo que NomeProduto.exibicao faz na aplicação).
UPDATE produtos
SET nome = regexp_replace(btrim(nome), '\s+', ' ', 'g')
WHERE nome <> regexp_replace(btrim(nome), '\s+', ' ', 'g');

-- 2. Chave de comparação. A tabela de acentos é a mesma de NomeProduto (sem a extensão unaccent, que exigiria
-- superusuário e não pode ser usada direto num índice).
ALTER TABLE produtos ADD COLUMN nome_normalizado VARCHAR(255);

UPDATE produtos
SET nome_normalizado = lower(translate(nome,
        'áàâãäéèêëíìîïóòôõöúùûüçñÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇÑ',
        'aaaaaeeeeiiiiooooouuuucnAAAAAEEEEIIIIOOOOOUUUUCN'));

-- 3. Duplicados já existentes: o mais antigo fica com o nome; os demais ganham um sufixo " (2)", " (3)"...
-- Nada é apagado, porque movimentações e cardápios apontam para eles; a nutricionista confere e exclui depois.
WITH ranqueados AS (
    SELECT id,
           row_number() OVER (PARTITION BY nome_normalizado ORDER BY criado_em, id) AS ordem
    FROM produtos
)
UPDATE produtos p
SET nome = p.nome || ' (' || r.ordem || ')',
    nome_normalizado = p.nome_normalizado || ' (' || r.ordem || ')'
FROM ranqueados r
WHERE p.id = r.id
  AND r.ordem > 1;

ALTER TABLE produtos ALTER COLUMN nome_normalizado SET NOT NULL;
CREATE UNIQUE INDEX uk_produtos_nome_normalizado ON produtos (nome_normalizado);
