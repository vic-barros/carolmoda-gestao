-- Fechamento do caixa com conferência opcional: cada destino (gaveta, maquineta, conta do CNPJ) pode ser
-- conferido ou não. Sem conferência, o esperado fica gravado e o conferido e a diferença ficam nulos.
ALTER TABLE conferencia_caixa ALTER COLUMN conferido DROP NOT NULL;
ALTER TABLE conferencia_caixa ALTER COLUMN diferenca DROP NOT NULL;
ALTER TABLE conferencia_caixa ADD CONSTRAINT ck_conferencia_caixa_conferido
    CHECK ((conferido IS NULL) = (diferenca IS NULL));
