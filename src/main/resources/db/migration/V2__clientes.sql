-- Clientes da loja (RF45). Base do crediário: toda conta a prazo pertence a uma cliente.
CREATE TABLE cliente (
    id              BIGSERIAL    PRIMARY KEY,
    nome            VARCHAR(120) NOT NULL,
    -- Nome em minúsculas e sem acentos, para "jose" encontrar "José".
    nome_busca      VARCHAR(120) NOT NULL,
    -- Só os 11 dígitos, sem pontos nem traço. Opcional até a lojista decidir se é obrigatório.
    cpf             VARCHAR(11),
    -- Só os dígitos, com DDD (10 ou 11). Usado nos lembretes por WhatsApp.
    telefone        VARCHAR(11)  NOT NULL,
    endereco        VARCHAR(200),
    observacoes     VARCHAR(500),
    ativo           BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em       TIMESTAMP    NOT NULL,
    criado_por      BIGINT       NOT NULL REFERENCES usuario (id),
    atualizado_em   TIMESTAMP,
    atualizado_por  BIGINT       REFERENCES usuario (id),
    CONSTRAINT uk_cliente_cpf UNIQUE (cpf)
);

CREATE INDEX ix_cliente_nome_busca ON cliente (nome_busca);
CREATE INDEX ix_cliente_telefone ON cliente (telefone);

COMMENT ON TABLE cliente IS 'Clientes da loja (RF45)';
