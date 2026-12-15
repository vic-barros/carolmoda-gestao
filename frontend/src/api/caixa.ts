import { api } from './cliente';

/** Tipos iguais aos records do módulo caixa no backend. */
export type FormaDePagamento = 'DINHEIRO' | 'DEBITO' | 'CREDITO' | 'PIX_MAQUINETA' | 'PIX_CNPJ' | 'CREDIARIO' | 'CREDITO_DA_CLIENTE';
export type DestinoDoDinheiro = 'GAVETA' | 'MAQUINETA' | 'CONTA_CNPJ';
export type TipoDeMovimento = 'SANGRIA' | 'SUPRIMENTO';

export const NOME_DA_FORMA: Record<FormaDePagamento, string> = {
  DINHEIRO: 'Dinheiro',
  DEBITO: 'Débito',
  CREDITO: 'Crédito',
  PIX_MAQUINETA: 'Pix maquineta',
  PIX_CNPJ: 'Pix CNPJ',
  CREDIARIO: 'Crediário (a prazo)',
  CREDITO_DA_CLIENTE: 'Crédito da cliente',
};

export const NOME_DO_DESTINO: Record<DestinoDoDinheiro, string> = {
  GAVETA: 'Gaveta',
  MAQUINETA: 'Maquineta',
  CONTA_CNPJ: 'Conta do CNPJ',
};

export interface TotalPorForma {
  forma: FormaDePagamento;
  destino: DestinoDoDinheiro | null;
  vendas: number;
  recebimentos: number;
  valor: number;
}

export interface ConferenciaPorDestino {
  destino: DestinoDoDinheiro;
  esperado: number;
  conferido: number | null;
  diferenca: number | null;
}

export interface MovimentoDeCaixa {
  id: number;
  tipo: TipoDeMovimento;
  valor: number;
  motivo: string;
  registradoEm: string;
  registradoPor: number;
}

export interface SessaoDeCaixa {
  id: number;
  situacao: 'ABERTA' | 'FECHADA';
  trocoInicial: number;
  abertaEm: string;
  abertaPor: number;
  fechadaEm: string | null;
  fechadaPor: number | null;
  totalVendas: number;
  totalVendasNoCrediario: number;
  totalRecebidoCrediario: number;
  /** Devoluções de venda pagas em dinheiro neste caixa (saíram da gaveta). */
  totalDevolvidoEmDinheiro: number;
  totalSuprimentos: number;
  totalSangrias: number;
  dinheiroEsperadoNaGaveta: number;
  totaisPorForma: TotalPorForma[];
  destinos: ConferenciaPorDestino[];
  observacaoFechamento: string | null;
  movimentos: MovimentoDeCaixa[];
}

/** Valores conferidos no fechamento; o que ficar de fora fecha com o valor calculado pelo sistema. */
export interface Fechamento {
  dinheiroNaGaveta?: number;
  maquineta?: number;
  contaCnpj?: number;
  observacao: string;
}

/** O caixa aberto, ou null quando está fechado (o backend responde 204). */
export async function caixaAtual(): Promise<SessaoDeCaixa | null> {
  return (await api.get<SessaoDeCaixa | undefined>('/api/caixa/atual')) ?? null;
}

export function abrirCaixa(trocoInicial: number): Promise<SessaoDeCaixa> {
  return api.post<SessaoDeCaixa>('/api/caixa/abrir', { trocoInicial });
}

export function registrarMovimento(tipo: TipoDeMovimento, valor: number, motivo: string): Promise<SessaoDeCaixa> {
  const caminho = tipo === 'SANGRIA' ? '/api/caixa/sangria' : '/api/caixa/suprimento';
  return api.post<SessaoDeCaixa>(caminho, { valor, motivo });
}

export function fecharCaixa(fechamento: Fechamento): Promise<SessaoDeCaixa> {
  return api.post<SessaoDeCaixa>('/api/caixa/fechar', fechamento);
}
