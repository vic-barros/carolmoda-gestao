-- Prepara o banco da loja para restaurar um backup. Rode como postgres, COM O SISTEMA PARADO:
--   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -f 3-preparar-restauracao.sql
--
-- Não apaga o banco atual: ele vira carolmoda_antes_da_restauracao. Se a restauração der errado,
-- dá para voltar (veja o guia). Um banco novo e vazio, igual ao do 1-criar-banco.sql, fica no lugar.

\set ON_ERROR_STOP on

-- A cópia de uma restauração anterior, se houver, sai para dar lugar à nova.
DROP DATABASE IF EXISTS carolmoda_antes_da_restauracao;
ALTER DATABASE carolmoda RENAME TO carolmoda_antes_da_restauracao;

CREATE DATABASE carolmoda
    WITH OWNER = carolmoda
    ENCODING = 'UTF8'
    TEMPLATE = template0;

REVOKE ALL ON DATABASE carolmoda FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE carolmoda TO carolmoda;
ALTER DATABASE carolmoda SET timezone TO 'America/Sao_Paulo';

-- A cópia antiga fica fechada para o sistema (só o postgres entra).
REVOKE ALL ON DATABASE carolmoda_antes_da_restauracao FROM carolmoda;
