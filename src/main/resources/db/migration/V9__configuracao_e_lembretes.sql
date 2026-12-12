-- Configurações da loja (RF50, RF41) e registro dos lembretes enviados pelo WhatsApp (RF42, RF43).

-- Uma linha só (id = 1): dados que saem no comprovante, antecedência do aviso e textos dos lembretes.
CREATE TABLE configuracao_loja (
    id                        INTEGER       PRIMARY KEY CHECK (id = 1),
    nome_da_loja              VARCHAR(100)  NOT NULL,
    razao_social              VARCHAR(150),
    cnpj                      VARCHAR(14),
    endereco                  VARCHAR(200),
    telefone                  VARCHAR(11),
    chave_pix                 VARCHAR(100),
    dias_de_antecedencia      INTEGER       NOT NULL CHECK (dias_de_antecedencia BETWEEN 0 AND 15),
    texto_lembrete_a_vencer   VARCHAR(500)  NOT NULL,
    texto_lembrete_vencida    VARCHAR(500)  NOT NULL,
    rodape_do_comprovante     VARCHAR(300),
    atualizada_em             TIMESTAMP,
    atualizada_por            BIGINT        REFERENCES usuario (id)
);

INSERT INTO configuracao_loja (id, nome_da_loja, dias_de_antecedencia, texto_lembrete_a_vencer, texto_lembrete_vencida,
                               rodape_do_comprovante)
VALUES (1, 'Carol Moda', 3,
        'Olá, {nome}! Aqui é da {loja}. Passando para lembrar que sua parcela de {valor} vence em {vencimento}. Obrigada!',
        'Olá, {nome}! Aqui é da {loja}. Sua parcela de {valor} venceu em {vencimento}. Quando puder, passe na loja para acertar. Obrigada!',
        'Obrigada pela preferência!');

-- Cada vez que alguém abre o lembrete de uma parcela no WhatsApp, fica registrado (para não mandar duas vezes no dia).
CREATE TABLE lembrete_enviado (
    id           BIGSERIAL  PRIMARY KEY,
    parcela_id   BIGINT     NOT NULL REFERENCES parcela (id),
    enviado_em   TIMESTAMP  NOT NULL,
    enviado_por  BIGINT     NOT NULL REFERENCES usuario (id)
);

CREATE INDEX ix_lembrete_enviado_parcela ON lembrete_enviado (parcela_id);
