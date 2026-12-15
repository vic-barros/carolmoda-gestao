-- Cria o usuário e o banco do sistema no computador da LOJA.
-- (No seu computador de desenvolvimento, use docs/banco/criar-banco.sql, que cria também o banco de testes.)
--
-- 1. Copie este arquivo para a área de trabalho e troque SENHA-DO-SISTEMA pela senha do usuário carolmoda
--    (a mesma que vai no DB_PASSWORD do .env).
-- 2. Rode, como o superusuário postgres:
--      & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -f 1-criar-banco.sql
-- 3. APAGUE a cópia com a senha depois de rodar. A senha fica só no .env e no envelope das senhas.
--
-- As tabelas não são criadas aqui: o sistema (Flyway) cria tudo na primeira vez que sobe.

\set ON_ERROR_STOP on

-- Usuário do sistema: não é superusuário, não cria bancos nem outros usuários.
CREATE ROLE carolmoda WITH LOGIN PASSWORD 'SENHA-DO-SISTEMA'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION
    CONNECTION LIMIT 15;

CREATE DATABASE carolmoda
    WITH OWNER = carolmoda
    ENCODING = 'UTF8'
    TEMPLATE = template0;

-- Só o usuário carolmoda (e o postgres) se conectam ao banco da loja.
REVOKE ALL ON DATABASE carolmoda FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE carolmoda TO carolmoda;

-- Fuso da loja, para datas e horas gravadas pelo banco.
ALTER DATABASE carolmoda SET timezone TO 'America/Sao_Paulo';
