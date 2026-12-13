-- Histórico dos backups do banco (RNF06). Cada execução grava uma linha ao terminar, com sucesso ou falha.
CREATE TABLE backup_realizado (
    id              BIGSERIAL     PRIMARY KEY,
    motivo          VARCHAR(20)   NOT NULL CHECK (motivo IN ('FECHAMENTO_DO_CAIXA', 'INICIALIZACAO', 'MANUAL')),
    situacao        VARCHAR(10)   NOT NULL CHECK (situacao IN ('SUCESSO', 'FALHA')),
    iniciado_em     TIMESTAMP     NOT NULL,
    concluido_em    TIMESTAMP     NOT NULL,
    arquivo         VARCHAR(200),
    tamanho_bytes   BIGINT,
    copia_nuvem     VARCHAR(20)   NOT NULL,
    copia_hd        VARCHAR(20)   NOT NULL,
    erro            VARCHAR(1000),
    solicitado_por  BIGINT        REFERENCES usuario (id)
);

CREATE INDEX ix_backup_realizado_concluido_em ON backup_realizado (concluido_em);
