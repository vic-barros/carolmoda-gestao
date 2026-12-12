-- Estorno de recebimento do crediário: anula um pagamento lançado errado (cliente errada, valor errado).
-- O recebimento original nunca é apagado nem alterado. O estorno é um registro novo:
--   * os abatimentos do recebimento deixam de contar, e as parcelas voltam a dever aquele valor;
--   * o valor sai do caixa aberto no dia do estorno (um dia já fechado não muda, RN10).
CREATE TABLE estorno_recebimento (
    id               BIGSERIAL     PRIMARY KEY,
    recebimento_id   BIGINT        NOT NULL REFERENCES recebimento_crediario (id),
    sessao_caixa_id  BIGINT        NOT NULL REFERENCES sessao_caixa (id),
    motivo           VARCHAR(200)  NOT NULL,
    estornado_em     TIMESTAMP     NOT NULL,
    estornado_por    BIGINT        NOT NULL REFERENCES usuario (id),
    CONSTRAINT uk_estorno_recebimento UNIQUE (recebimento_id)
);

CREATE INDEX ix_estorno_recebimento_sessao ON estorno_recebimento (sessao_caixa_id);
