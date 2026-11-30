-- Grade do cardápio semanal (#508), antes guardada em arquivo JSON pela rota local do Next.js.
-- Uma linha só: a semana vigente, que é o que as telas de cardápio, consumo e TVs usam.
-- JSONB porque a grade é um documento (dia > refeição > campos); o formato é validado na aplicação.
CREATE TABLE cardapio_semanal (
    id SMALLINT PRIMARY KEY CONSTRAINT ck_cardapio_semanal_linha_unica CHECK (id = 1),
    conteudo JSONB NOT NULL,
    atualizado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_por UUID NOT NULL REFERENCES usuarios(id)
);
