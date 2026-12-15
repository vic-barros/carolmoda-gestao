-- Verificação mensal do banco (só lê, não muda nada).
--   & "C:\Program Files\PostgreSQL\18\bin\psql.exe" -U carolmoda -d carolmoda -f verificar-banco.sql

\echo '== Tamanho do banco'
SELECT pg_size_pretty(pg_database_size(current_database())) AS tamanho;

\echo '== Maiores tabelas'
SELECT relname AS tabela,
       pg_size_pretty(pg_total_relation_size(relid)) AS tamanho,
       n_live_tup AS linhas
FROM pg_stat_user_tables
ORDER BY pg_total_relation_size(relid) DESC
LIMIT 10;

\echo '== Limpeza automática (autovacuum): linhas mortas e última limpeza'
SELECT relname AS tabela, n_dead_tup AS linhas_mortas,
       last_autovacuum, last_autoanalyze
FROM pg_stat_user_tables
ORDER BY n_dead_tup DESC
LIMIT 10;

\echo '== Conexões abertas'
SELECT usename AS usuario, state AS situacao, count(*) AS conexoes
FROM pg_stat_activity
WHERE datname = 'carolmoda'
GROUP BY usename, state;

\echo '== Últimas atualizações do banco (Flyway)'
SELECT version AS versao, description AS descricao, installed_on AS quando, success AS ok
FROM flyway_schema_history
ORDER BY installed_rank DESC
LIMIT 5;

\echo '== Últimos backups'
SELECT concluido_em AS quando, motivo, situacao, copia_nuvem AS nuvem, copia_hd AS hd, erro
FROM backup_realizado
ORDER BY id DESC
LIMIT 5;
