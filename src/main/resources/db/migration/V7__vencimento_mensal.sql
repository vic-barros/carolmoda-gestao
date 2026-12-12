-- Parcelas mensais: o costume da loja é vencer no mesmo dia do mês seguinte (compra em 10/11 vence em 10/12).
-- intervalo_dias passa a ser opcional: vazio quer dizer parcelas mensais (o padrão);
-- preenchido, as parcelas vencem a cada tantos dias, como antes.
-- As contas já gravadas continuam com o intervalo que tinham.
ALTER TABLE conta_crediario ALTER COLUMN intervalo_dias DROP NOT NULL;
