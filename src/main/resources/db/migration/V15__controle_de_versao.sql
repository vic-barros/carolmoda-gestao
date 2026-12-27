-- Controle de versão (lock otimista) nos cadastros que as usuárias editam por formulário: se duas pessoas
-- salvarem o mesmo cadastro a partir da mesma versão, a segunda recebe um aviso em vez de apagar a primeira.
ALTER TABLE cliente ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
ALTER TABLE familia ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
ALTER TABLE configuracao_loja ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
ALTER TABLE usuario ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
