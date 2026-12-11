-- Lançamento de vendas sem itens (fase 1: RF11–RF14) e fechamento do caixa por destino (RF28, RF29).

-- Venda: valor total, descrição opcional ("2 blusas e 1 sandália") e a sessão de caixa em que entrou.
-- Na fase 2 a venda ganha itens; as vendas antigas continuam valendo sem eles.
CREATE TABLE venda (
    id                   BIGSERIAL     PRIMARY KEY,
    sessao_caixa_id      BIGINT        NOT NULL REFERENCES sessao_caixa (id),
    valor_total          NUMERIC(12,2) NOT NULL CHECK (valor_total > 0),
    descricao            VARCHAR(200),
    dinheiro_recebido    NUMERIC(12,2) CHECK (dinheiro_recebido >= 0),
    troco                NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (troco >= 0),
    situacao             VARCHAR(10)   NOT NULL CHECK (situacao IN ('CONCLUIDA', 'CANCELADA')),
    registrada_em        TIMESTAMP     NOT NULL,
    registrada_por       BIGINT        NOT NULL REFERENCES usuario (id),
    cancelada_em         TIMESTAMP,
    cancelada_por        BIGINT        REFERENCES usuario (id),
    motivo_cancelamento  VARCHAR(200),
    CONSTRAINT ck_venda_cancelamento CHECK (
        (situacao = 'CANCELADA') = (cancelada_em IS NOT NULL AND cancelada_por IS NOT NULL AND motivo_cancelamento IS NOT NULL)
    )
);

CREATE INDEX ix_venda_sessao_caixa ON venda (sessao_caixa_id);
CREATE INDEX ix_venda_registrada_em ON venda (registrada_em);

-- Formas de pagamento de cada venda (RF12, RF13). A forma define o destino do dinheiro (RN02):
-- dinheiro vai para a gaveta; débito, crédito e Pix na maquineta, para a maquineta; Pix no CNPJ, para a conta.
-- Crediário e cartão de troca entram nas próximas migrações (o CHECK abaixo será trocado).
CREATE TABLE pagamento_venda (
    id               BIGSERIAL     PRIMARY KEY,
    venda_id         BIGINT        NOT NULL REFERENCES venda (id),
    forma            VARCHAR(20)   NOT NULL,
    valor            NUMERIC(12,2) NOT NULL CHECK (valor > 0),
    parcelas_cartao  INTEGER       CHECK (parcelas_cartao BETWEEN 1 AND 12),
    CONSTRAINT ck_pagamento_venda_forma CHECK (forma IN ('DINHEIRO', 'DEBITO', 'CREDITO', 'PIX_MAQUINETA', 'PIX_CNPJ')),
    CONSTRAINT ck_pagamento_venda_parcelas CHECK (parcelas_cartao IS NULL OR forma = 'CREDITO'),
    CONSTRAINT uk_pagamento_venda_forma UNIQUE (venda_id, forma)
);

-- Fechamento: para cada destino, o valor esperado (calculado pelo sistema), o conferido
-- (contado na gaveta, lido no relatório da maquineta ou no extrato do Pix) e a diferença.
CREATE TABLE conferencia_caixa (
    id         BIGSERIAL     PRIMARY KEY,
    sessao_id  BIGINT        NOT NULL REFERENCES sessao_caixa (id),
    destino    VARCHAR(12)   NOT NULL CHECK (destino IN ('GAVETA', 'MAQUINETA', 'CONTA_CNPJ')),
    esperado   NUMERIC(12,2) NOT NULL,
    conferido  NUMERIC(12,2) NOT NULL CHECK (conferido >= 0),
    diferenca  NUMERIC(12,2) NOT NULL,
    CONSTRAINT uk_conferencia_caixa_destino UNIQUE (sessao_id, destino)
);

-- Explicação obrigatória quando algum destino fecha com diferença.
ALTER TABLE sessao_caixa ADD COLUMN observacao_fechamento VARCHAR(500);
