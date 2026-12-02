-- Trilha de auditoria e anonimização de contas (#470).

-- Só inclusão: quem fez, quando, o quê e sobre qual registro. Guarda só IDs, nunca nome ou e-mail, para a
-- anonimização de uma conta não deixar dado pessoal para trás. ator_id é nulo quando não há usuário autenticado
-- (falha de login).
CREATE TABLE auditoria (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ocorrido_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    acao VARCHAR(50) NOT NULL,
    ator_id UUID REFERENCES usuarios(id),
    alvo_tipo VARCHAR(30) NOT NULL,
    alvo_id UUID,
    detalhe VARCHAR(255)
);

CREATE INDEX idx_auditoria_ocorrido_em ON auditoria (ocorrido_em);
CREATE INDEX idx_auditoria_ator_id ON auditoria (ator_id);
CREATE INDEX idx_auditoria_alvo_id ON auditoria (alvo_id);

-- O papel de runtime recebe UPDATE e DELETE em todas as tabelas (configure-postgres-roles.sh); o trigger
-- garante que nenhum registro da trilha seja alterado ou apagado, nem pela aplicação.
CREATE FUNCTION auditoria_somente_inclusao() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'A trilha de auditoria não aceita alteração nem exclusão';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_auditoria_somente_inclusao
    BEFORE UPDATE OR DELETE ON auditoria
    FOR EACH ROW EXECUTE FUNCTION auditoria_somente_inclusao();

-- Preenchida quando o ADMIN anonimiza uma conta desativada: nome e e-mail já foram substituídos.
ALTER TABLE usuarios ADD COLUMN anonimizado_em TIMESTAMPTZ;
