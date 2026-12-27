-- Busca por trecho do nome, do CPF e do telefone (LIKE '%texto%'). O índice comum (B-tree) só ajuda quando o texto
-- digitado está no começo; o pg_trgm indexa pedaços de 3 letras e serve para o trecho em qualquer posição.
--
-- O pg_trgm vem junto com o PostgreSQL (módulos "contrib" do instalador) e é "trusted": o dono do banco (o usuário
-- carolmoda, ver docs/banco/criar-banco.sql) pode criá-la sem ser superusuário.
--
-- Se um dia o PostgreSQL da loja vier sem os módulos contrib, a migração não trava a subida do sistema: só pula os
-- índices (a busca continua funcionando, apenas sem índice) e avisa no log.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_available_extensions WHERE name = 'pg_trgm') THEN
        CREATE EXTENSION IF NOT EXISTS pg_trgm;
        CREATE INDEX ix_cliente_nome_busca_trecho ON cliente USING gin (nome_busca gin_trgm_ops);
        CREATE INDEX ix_cliente_cpf_trecho ON cliente USING gin (cpf gin_trgm_ops);
        CREATE INDEX ix_cliente_telefone_trecho ON cliente USING gin (telefone gin_trgm_ops);
        CREATE INDEX ix_familia_nome_busca_trecho ON familia USING gin (nome_busca gin_trgm_ops);
    ELSE
        RAISE WARNING 'Extensão pg_trgm indisponível: a busca por trecho fica sem índice.';
    END IF;
END
$$;
