-- Importação dos crediários em papel (RF37).
-- Cada planilha importada vira um registro em "importacao"; cada linha da planilha vira uma conta do
-- crediário com origem PAPEL, sem venda, com uma parcela só: o valor que a cliente ainda deve.

CREATE TABLE importacao (
    id                   BIGSERIAL     PRIMARY KEY,
    arquivo              VARCHAR(200)  NOT NULL,
    -- SHA-256 do arquivo: a mesma planilha não é importada duas vezes
    hash_arquivo         VARCHAR(64)   NOT NULL,
    linhas               INTEGER       NOT NULL CHECK (linhas > 0),
    clientes_novas       INTEGER       NOT NULL CHECK (clientes_novas >= 0),
    clientes_existentes  INTEGER       NOT NULL CHECK (clientes_existentes >= 0),
    familias_novas       INTEGER       NOT NULL CHECK (familias_novas >= 0),
    compras              INTEGER       NOT NULL CHECK (compras > 0),
    valor_total          NUMERIC(12,2) NOT NULL CHECK (valor_total > 0),
    importada_em         TIMESTAMP     NOT NULL,
    importada_por        BIGINT        NOT NULL REFERENCES usuario (id),
    CONSTRAINT uk_importacao_hash UNIQUE (hash_arquivo)
);

-- De onde veio a conta: de uma venda lançada no sistema ou de uma ficha em papel.
ALTER TABLE conta_crediario ADD COLUMN origem VARCHAR(10) NOT NULL DEFAULT 'VENDA';
ALTER TABLE conta_crediario ALTER COLUMN origem DROP DEFAULT;

-- Dia da compra. Nas contas de venda é o dia em que a conta foi criada.
ALTER TABLE conta_crediario ADD COLUMN data_da_compra DATE;
UPDATE conta_crediario SET data_da_compra = criada_em::date;
ALTER TABLE conta_crediario ALTER COLUMN data_da_compra SET NOT NULL;

-- O que comprou, quando veio do papel (na venda, a descrição fica na própria venda).
ALTER TABLE conta_crediario ADD COLUMN descricao VARCHAR(200);
ALTER TABLE conta_crediario ADD COLUMN importacao_id BIGINT REFERENCES importacao (id);
ALTER TABLE conta_crediario ALTER COLUMN venda_id DROP NOT NULL;

ALTER TABLE conta_crediario ADD CONSTRAINT ck_conta_crediario_origem CHECK (
    (origem = 'VENDA' AND venda_id IS NOT NULL AND importacao_id IS NULL)
    OR (origem = 'PAPEL' AND venda_id IS NULL AND importacao_id IS NOT NULL));

CREATE INDEX ix_conta_crediario_importacao ON conta_crediario (importacao_id);
