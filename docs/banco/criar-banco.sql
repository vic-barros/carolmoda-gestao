-- Cria o usuário e o banco do sistema no PostgreSQL.
-- Rode uma única vez, conectada como o superusuário "postgres":
--   psql -U postgres -f docs/banco/criar-banco.sql
--
-- Antes de rodar, troque a senha abaixo e use a mesma no DB_PASSWORD do seu .env.
-- As tabelas não são criadas aqui: o Flyway cria tudo quando a aplicação sobe.

CREATE ROLE carolmoda WITH LOGIN PASSWORD 'troque-esta-senha';

CREATE DATABASE carolmoda
    WITH OWNER = carolmoda
    ENCODING = 'UTF8'
    TEMPLATE = template0;
