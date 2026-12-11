-- Caixa (RF25, RF26): cada dia de trabalho é uma sessão, aberta com o troco inicial.
-- A loja tem um caixa só, então no máximo uma sessão pode estar aberta.
CREATE TABLE sessao_caixa (
    id             BIGSERIAL     PRIMARY KEY,
    situacao       VARCHAR(10)   NOT NULL CHECK (situacao IN ('ABERTA', 'FECHADA')),
    troco_inicial  NUMERIC(12,2) NOT NULL CHECK (troco_inicial >= 0),
    aberta_em      TIMESTAMP     NOT NULL,
    aberta_por     BIGINT        NOT NULL REFERENCES usuario (id),
    fechada_em     TIMESTAMP,
    fechada_por    BIGINT        REFERENCES usuario (id)
);

-- Garante, no próprio banco, que nunca existam duas sessões abertas ao mesmo tempo.
CREATE UNIQUE INDEX uk_sessao_caixa_uma_aberta ON sessao_caixa ((situacao)) WHERE situacao = 'ABERTA';

-- Sangrias (retiradas) e suprimentos (reforços) de dinheiro na gaveta.
-- Nunca são editados nem apagados: um engano é corrigido com um lançamento contrário.
CREATE TABLE movimento_caixa (
    id              BIGSERIAL     PRIMARY KEY,
    sessao_id       BIGINT        NOT NULL REFERENCES sessao_caixa (id),
    tipo            VARCHAR(12)   NOT NULL CHECK (tipo IN ('SANGRIA', 'SUPRIMENTO')),
    valor           NUMERIC(12,2) NOT NULL CHECK (valor > 0),
    motivo          VARCHAR(200)  NOT NULL,
    registrado_em   TIMESTAMP     NOT NULL,
    registrado_por  BIGINT        NOT NULL REFERENCES usuario (id)
);

CREATE INDEX ix_movimento_caixa_sessao ON movimento_caixa (sessao_id);
