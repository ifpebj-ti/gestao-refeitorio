-- Usuários dos testes de carga (#567). Só para banco LOCAL, nunca para o servidor.
-- Um usuário por VU: o limite de requisições e a auditoria são por usuário, então VUs dividindo uma conta
-- distorceriam o resultado. A senha de teste é CargaK6-somente-local (hash BCrypt abaixo); o domínio
-- .invalid nunca recebe e-mail. NUTRICIONISTA pode ler o catálogo e registrar entrada e saída.
INSERT INTO usuarios (nome, email, senha_hash, perfil, ativo, provedor_autenticacao)
SELECT 'Carga ' || lpad(n::text, 2, '0'),
       'carga-' || lpad(n::text, 2, '0') || '@carga.invalid',
       '$2a$10$i0r4NhktGQjdBdCM4V6pUuyR0KutQnYpOnK5WZk77gUMS8PSDUC2C',
       'NUTRICIONISTA',
       true,
       'LOCAL'
FROM generate_series(1, 60) AS n
ON CONFLICT (email) DO NOTHING;
