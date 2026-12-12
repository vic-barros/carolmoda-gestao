-- Crediário (RF18–RF22, RF38): contas em até 4 parcelas, recebimentos e o que cada recebimento abateu.
-- Nada aqui é editado ou apagado: o que foi pago sai da soma dos abatimentos, e a situação de cada
-- parcela (paga, vencida, a vencer) é calculada a partir do vencimento e do que já foi pago.

-- Venda no crediário: nova forma de pagamento. Ela não vai para nenhum destino de dinheiro.
ALTER TABLE pagamento_venda DROP CONSTRAINT ck_pagamento_venda_forma;
ALTER TABLE pagamento_venda ADD CONSTRAINT ck_pagamento_venda_forma
    CHECK (forma IN ('DINHEIRO', 'DEBITO', 'CREDITO', 'PIX_MAQUINETA', 'PIX_CNPJ', 'CREDIARIO'));

-- Cliente da venda: obrigatória no crediário (RN05), opcional nas outras vendas.
ALTER TABLE venda ADD COLUMN cliente_id BIGINT REFERENCES cliente (id);
CREATE INDEX ix_venda_cliente ON venda (cliente_id);

-- Conta do crediário: a parte da venda que ficou a prazo, dividida em parcelas.
CREATE TABLE conta_crediario (
    id                   BIGSERIAL     PRIMARY KEY,
    cliente_id           BIGINT        NOT NULL REFERENCES cliente (id),
    venda_id             BIGINT        NOT NULL REFERENCES venda (id),
    valor_total          NUMERIC(12,2) NOT NULL CHECK (valor_total > 0),
    numero_parcelas      INTEGER       NOT NULL CHECK (numero_parcelas BETWEEN 1 AND 4),
    primeiro_vencimento  DATE          NOT NULL,
    intervalo_dias       INTEGER       NOT NULL CHECK (intervalo_dias BETWEEN 1 AND 90),
    situacao             VARCHAR(10)   NOT NULL CHECK (situacao IN ('ABERTA', 'CANCELADA')),
    criada_em            TIMESTAMP     NOT NULL,
    criada_por           BIGINT        NOT NULL REFERENCES usuario (id),
    cancelada_em         TIMESTAMP,
    cancelada_por        BIGINT        REFERENCES usuario (id),
    CONSTRAINT uk_conta_crediario_venda UNIQUE (venda_id)
);

CREATE INDEX ix_conta_crediario_cliente ON conta_crediario (cliente_id);

-- Parcelas: os centavos que não dividem exato ficam na primeira (RN18). Sem juros nem multa (RN13).
CREATE TABLE parcela (
    id          BIGSERIAL     PRIMARY KEY,
    conta_id    BIGINT        NOT NULL REFERENCES conta_crediario (id),
    numero      INTEGER       NOT NULL CHECK (numero BETWEEN 1 AND 4),
    vencimento  DATE          NOT NULL,
    valor       NUMERIC(12,2) NOT NULL CHECK (valor > 0),
    CONSTRAINT uk_parcela_numero UNIQUE (conta_id, numero)
);

CREATE INDEX ix_parcela_vencimento ON parcela (vencimento);

-- Recebimento de crediário (RF19, RF20): entra no caixa aberto, em qualquer forma menos o próprio crediário.
CREATE TABLE recebimento_crediario (
    id                 BIGSERIAL     PRIMARY KEY,
    cliente_id         BIGINT        NOT NULL REFERENCES cliente (id),
    sessao_caixa_id    BIGINT        NOT NULL REFERENCES sessao_caixa (id),
    valor              NUMERIC(12,2) NOT NULL CHECK (valor > 0),
    forma              VARCHAR(20)   NOT NULL
        CHECK (forma IN ('DINHEIRO', 'DEBITO', 'CREDITO', 'PIX_MAQUINETA', 'PIX_CNPJ')),
    dinheiro_recebido  NUMERIC(12,2) CHECK (dinheiro_recebido >= 0),
    troco              NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (troco >= 0),
    observacao         VARCHAR(200),
    recebido_em        TIMESTAMP     NOT NULL,
    recebido_por       BIGINT        NOT NULL REFERENCES usuario (id),
    CONSTRAINT ck_recebimento_dinheiro CHECK (dinheiro_recebido IS NULL OR forma = 'DINHEIRO')
);

CREATE INDEX ix_recebimento_crediario_cliente ON recebimento_crediario (cliente_id);
CREATE INDEX ix_recebimento_crediario_sessao ON recebimento_crediario (sessao_caixa_id);

-- Quanto de cada recebimento foi para cada parcela, da mais antiga para a mais nova (RN06).
CREATE TABLE abatimento (
    id              BIGSERIAL     PRIMARY KEY,
    recebimento_id  BIGINT        NOT NULL REFERENCES recebimento_crediario (id),
    parcela_id      BIGINT        NOT NULL REFERENCES parcela (id),
    valor           NUMERIC(12,2) NOT NULL CHECK (valor > 0),
    CONSTRAINT uk_abatimento_parcela UNIQUE (recebimento_id, parcela_id)
);

CREATE INDEX ix_abatimento_parcela ON abatimento (parcela_id);
