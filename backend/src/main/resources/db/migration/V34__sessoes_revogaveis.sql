-- Revogação de sessões JWT (#460).

-- Contador de sessão: vai dentro do token, e subir o valor derruba todas as sessões do usuário de uma vez
-- (senha redefinida ou removida, conta desativada, perfil alterado). Tokens emitidos antes desta migration
-- não têm o contador e valem como 0, então ninguém é desconectado no deploy.
ALTER TABLE usuarios ADD COLUMN versao_sessao INTEGER NOT NULL DEFAULT 0;

-- Tokens encerrados pelo logout, um por sessão: os outros aparelhos da mesma conta continuam logados.
-- expira_em é quando o token deixaria de valer sozinho; depois disso a linha pode ser apagada.
CREATE TABLE tokens_revogados (
    jti UUID PRIMARY KEY,
    expira_em TIMESTAMPTZ NOT NULL,
    revogado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_tokens_revogados_expira_em ON tokens_revogados (expira_em);
