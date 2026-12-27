-- Índices que faltavam, conferidos contra as consultas do sistema. O PostgreSQL não cria índice em coluna FK
-- sozinho, só na chave primária e em UNIQUE.

-- Filtros por período do movimento, dos relatórios e da exportação.
CREATE INDEX ix_recebimento_crediario_recebido_em ON recebimento_crediario (recebido_em);
CREATE INDEX ix_estorno_recebimento_estornado_em ON estorno_recebimento (estornado_em);
CREATE INDEX ix_devolucao_registrada_em ON devolucao (registrada_em);
CREATE INDEX ix_movimento_caixa_registrado_em ON movimento_caixa (registrado_em);

-- FKs usadas em busca: o crédito de uma venda cancelada, de um pagamento estornado ou de uma devolução.
CREATE INDEX ix_credito_cliente_venda ON credito_cliente (venda_id);
CREATE INDEX ix_credito_cliente_recebimento ON credito_cliente (recebimento_id);
CREATE INDEX ix_credito_cliente_devolucao ON credito_cliente (devolucao_id);
CREATE INDEX ix_devolucao_cliente ON devolucao (cliente_id);

-- As colunas "feito por" (registrada_por, aberta_por, criado_por...) ficam sem índice de propósito: apontam para
-- usuario, que nunca é apagada, e nenhuma consulta filtra por elas.
