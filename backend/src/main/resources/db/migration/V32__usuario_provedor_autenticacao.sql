-- Cada conta entra por um provedor só (#464): GOOGLE (conta institucional) ou LOCAL (e-mail e senha).
-- Sem isso, uma conta do Google podia ganhar uma senha local paralela.
ALTER TABLE usuarios
    ADD COLUMN provedor_autenticacao VARCHAR(10) NOT NULL DEFAULT 'GOOGLE'
        CONSTRAINT ck_usuarios_provedor CHECK (provedor_autenticacao IN ('GOOGLE', 'LOCAL'));

-- Quem já tem senha é quem o ADMIN liberou para o login local (contas de teste e o ADMIN local).
UPDATE usuarios SET provedor_autenticacao = 'LOCAL' WHERE senha_hash IS NOT NULL;

-- Conta do Google nunca guarda senha, nem por inserção feita direto no banco.
ALTER TABLE usuarios
    ADD CONSTRAINT ck_usuarios_senha_so_local CHECK (provedor_autenticacao = 'LOCAL' OR senha_hash IS NULL);
