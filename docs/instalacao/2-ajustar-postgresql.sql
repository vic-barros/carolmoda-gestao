-- Ajustes de segurança e desempenho do PostgreSQL para o computador da loja
-- (Windows, 8 GB de memória, um único sistema usando o banco).
--
-- Rode como postgres:
--   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U postgres -f 2-ajustar-postgresql.sql
-- Depois REINICIE o serviço do PostgreSQL (services.msc → postgresql-x64-18 → Reiniciar):
-- alguns ajustes (memória, conexões, endereço) só valem depois de reiniciar.
--
-- O ALTER SYSTEM grava em postgresql.auto.conf, que vale por cima do postgresql.conf.
-- Para desfazer um ajuste: ALTER SYSTEM RESET nome_do_ajuste; e reinicie.

\set ON_ERROR_STOP on

-- ---------------------------------------------------------------- Segurança
-- Só aceita conexões do próprio computador. O instalador do Windows deixa '*' (qualquer endereço).
ALTER SYSTEM SET listen_addresses = 'localhost';
-- Senhas guardadas com SCRAM (o padrão atual; MD5 é antigo).
ALTER SYSTEM SET password_encryption = 'scram-sha-256';
-- Uma transação esquecida aberta não segura o banco para sempre.
ALTER SYSTEM SET idle_in_transaction_session_timeout = '10min';

-- ---------------------------------------------------------------- Memória (8 GB, dividindo com navegador e WhatsApp)
-- Poucas conexões: o sistema usa no máximo 5 (pool) + backup + você pelo psql.
ALTER SYSTEM SET max_connections = 20;
-- Cache do próprio PostgreSQL. 512 MB sobra para um banco que vai ter poucas centenas de MB por anos.
ALTER SYSTEM SET shared_buffers = '512MB';
-- Quanto o Windows costuma ter de cache de disco livre para o banco (só orienta o planejador, não reserva nada).
ALTER SYSTEM SET effective_cache_size = '2GB';
-- Memória por ordenação/agrupamento nos relatórios.
ALTER SYSTEM SET work_mem = '8MB';
-- Memória para VACUUM e criação de índices.
ALTER SYSTEM SET maintenance_work_mem = '128MB';

-- ---------------------------------------------------------------- Disco
-- Computador com SSD: leitura fora de ordem custa quase o mesmo que em ordem.
-- Se o disco for HD comum (mecânico), apague a linha abaixo.
ALTER SYSTEM SET random_page_cost = 1.1;

-- ---------------------------------------------------------------- Registro (log)
ALTER SYSTEM SET timezone = 'America/Sao_Paulo';
ALTER SYSTEM SET log_timezone = 'America/Sao_Paulo';
-- Registra consultas que demoram mais de 1 segundo, para achar lentidão.
ALTER SYSTEM SET log_min_duration_statement = '1s';
-- Um arquivo de log por dia da semana, sobrescrito na semana seguinte (não enche o disco).
ALTER SYSTEM SET logging_collector = on;
ALTER SYSTEM SET log_filename = 'postgresql-%a.log';
ALTER SYSTEM SET log_rotation_age = '1d';
ALTER SYSTEM SET log_truncate_on_rotation = on;

-- NUNCA desligue fsync, synchronous_commit ou full_page_writes para "ganhar velocidade":
-- numa queda de energia, isso pode corromper o banco.
