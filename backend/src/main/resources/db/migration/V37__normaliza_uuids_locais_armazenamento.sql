-- Leva os locais padrão para os UUIDs fixos (#547). A V4 original gera UUIDs aleatórios e não pode ser editada,
-- porque já foi aplicada em produção. Sem ON UPDATE CASCADE na FK, o local é recriado com o UUID fixo, as
-- movimentações passam para ele e o antigo é apagado. Local que já tem o UUID fixo, ou UUID fixo usado por outro
-- nome (caso da V29), fica como está.
DO $$
DECLARE
    padrao RECORD;
    id_antigo UUID;
BEGIN
    FOR padrao IN
        SELECT * FROM (VALUES
            ('eddeb319-7af8-4d68-bd88-8a739c968c74'::UUID, 'Despensa'),
            ('e10aa4e1-9b74-4791-8b01-1a8efd93af8c'::UUID, 'Congelados/Refrigerados')
        ) AS p(id, nome)
    LOOP
        SELECT id INTO id_antigo FROM locais_armazenamento WHERE nome = padrao.nome;

        IF id_antigo IS NULL OR id_antigo = padrao.id
                OR EXISTS (SELECT 1 FROM locais_armazenamento WHERE id = padrao.id) THEN
            CONTINUE;
        END IF;

        -- O nome é UNIQUE: o antigo libera o nome antes de o novo ser inserido.
        UPDATE locais_armazenamento SET nome = nome || ' (antigo)' WHERE id = id_antigo;

        INSERT INTO locais_armazenamento (id, nome, criado_em)
        SELECT padrao.id, padrao.nome, criado_em FROM locais_armazenamento WHERE id = id_antigo;

        UPDATE movimentacoes SET local_id = padrao.id WHERE local_id = id_antigo;

        DELETE FROM locais_armazenamento WHERE id = id_antigo;
    END LOOP;
END $$;
