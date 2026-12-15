-- Devolução de venda e crédito da cliente (RF15, RF51, RN15, RN22).
-- Decisão da loja: o crédito fica no cadastro da cliente (sem cartão impresso), e a usuária escolhe
-- a cada devolução se devolve em dinheiro ou gera crédito.

-- Prazo para troca e devolução, contado da data da compra. A loja pode aumentar em datas especiais.
ALTER TABLE configuracao_loja ADD COLUMN prazo_troca_dias INTEGER NOT NULL DEFAULT 7
    CHECK (prazo_troca_dias BETWEEN 0 AND 90);

-- "Crédito da cliente" vira forma de pagamento na venda e no pagamento do crediário.
-- Como o crediário, não entra em nenhum destino de dinheiro.
ALTER TABLE pagamento_venda DROP CONSTRAINT ck_pagamento_venda_forma;
ALTER TABLE pagamento_venda ADD CONSTRAINT ck_pagamento_venda_forma
    CHECK (forma IN ('DINHEIRO', 'DEBITO', 'CREDITO', 'PIX_MAQUINETA', 'PIX_CNPJ', 'CREDIARIO', 'CREDITO_DA_CLIENTE'));

ALTER TABLE recebimento_crediario DROP CONSTRAINT recebimento_crediario_forma_check;
ALTER TABLE recebimento_crediario ADD CONSTRAINT ck_recebimento_crediario_forma
    CHECK (forma IN ('DINHEIRO', 'DEBITO', 'CREDITO', 'PIX_MAQUINETA', 'PIX_CNPJ', 'CREDITO_DA_CLIENTE'));

-- Devolução de uma venda. Nunca é editada nem apagada.
CREATE TABLE devolucao (
    id               BIGSERIAL     PRIMARY KEY,
    venda_id         BIGINT        NOT NULL REFERENCES venda (id),
    valor            NUMERIC(12,2) NOT NULL CHECK (valor > 0),
    motivo           VARCHAR(200)  NOT NULL,
    destino          VARCHAR(10)   NOT NULL CHECK (destino IN ('DINHEIRO', 'CREDITO')),
    -- Quem ficou com o crédito (destino CREDITO). Pode ser outra cliente quando a venda foi sem cliente.
    cliente_id       BIGINT        REFERENCES cliente (id),
    -- Caixa de onde saiu o dinheiro (destino DINHEIRO).
    sessao_caixa_id  BIGINT        REFERENCES sessao_caixa (id),
    registrada_em    TIMESTAMP     NOT NULL,
    registrada_por   BIGINT        NOT NULL REFERENCES usuario (id),
    CONSTRAINT ck_devolucao_destino CHECK (
        (destino = 'DINHEIRO' AND sessao_caixa_id IS NOT NULL) OR (destino = 'CREDITO' AND cliente_id IS NOT NULL))
);
CREATE INDEX ix_devolucao_venda ON devolucao (venda_id);
CREATE INDEX ix_devolucao_sessao ON devolucao (sessao_caixa_id);

-- Extrato do crédito de cada cliente: entradas positivas, usos negativos. Nunca é editado nem apagado;
-- o saldo é a soma. Cada linha aponta para o que a gerou.
CREATE TABLE credito_cliente (
    id               BIGSERIAL     PRIMARY KEY,
    cliente_id       BIGINT        NOT NULL REFERENCES cliente (id),
    tipo             VARCHAR(30)   NOT NULL CHECK (tipo IN (
                         'DEVOLUCAO', 'USO_EM_VENDA', 'USO_EM_PAGAMENTO', 'VENDA_CANCELADA', 'PAGAMENTO_ESTORNADO')),
    valor            NUMERIC(12,2) NOT NULL CHECK (valor <> 0),
    devolucao_id     BIGINT        REFERENCES devolucao (id),
    venda_id         BIGINT        REFERENCES venda (id),
    recebimento_id   BIGINT        REFERENCES recebimento_crediario (id),
    registrado_em    TIMESTAMP     NOT NULL,
    registrado_por   BIGINT        NOT NULL REFERENCES usuario (id)
);
CREATE INDEX ix_credito_cliente ON credito_cliente (cliente_id);
