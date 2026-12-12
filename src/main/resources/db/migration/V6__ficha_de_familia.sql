-- Ficha de família: agrupa clientes da mesma família no crediário.
-- Cada pessoa continua com o próprio cadastro, as próprias compras e a própria dívida;
-- a ficha só junta as pessoas para ver o total da família.
CREATE TABLE familia (
    id          BIGSERIAL     PRIMARY KEY,
    nome        VARCHAR(100)  NOT NULL,
    nome_busca  VARCHAR(100)  NOT NULL,
    criada_em   TIMESTAMP     NOT NULL,
    criada_por  BIGINT        NOT NULL REFERENCES usuario (id)
);

CREATE INDEX ix_familia_nome_busca ON familia (nome_busca);

-- Uma cliente faz parte de no máximo uma família.
ALTER TABLE cliente ADD COLUMN familia_id BIGINT REFERENCES familia (id);
CREATE INDEX ix_cliente_familia ON cliente (familia_id);
