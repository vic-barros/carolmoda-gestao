import type { FormaDePagamento } from './caixa';
import { api } from './cliente';
import type { VendasDoDia } from './vendas';

/** Endereços dos arquivos do movimento (RF32). O navegador baixa direto, com a sessão de quem está logada. */
export function enderecoDoMovimento(formato: 'pdf' | 'xlsx', de: string, ate: string): string {
  return `/api/relatorios/movimento.${formato}?` + new URLSearchParams({ de, ate });
}


export interface TotalPorFormaDeVenda {
  forma: FormaDePagamento;
  quantidade: number;
  valor: number;
}

export interface Comparacao {
  de: string;
  ate: string;
  total: number;
  quantidade: number;
  /** null quando o período anterior é zero */
  variacaoPercentual: number | null;
}

export interface TotalDoDia {
  data: string;
  quantidade: number;
  total: number;
}

/** DiaDeVendas no backend. */
export interface ResumoDoDia {
  data: string;
  totalVendido: number;
  quantidade: number;
  ticketMedio: number | null;
  recebidoCrediario: number;
  pagamentosDeCrediario: number;
  porForma: TotalPorFormaDeVenda[];
  semanaAnterior: Comparacao;
  vendas: VendasDoDia;
}

export interface FormaComparada {
  forma: FormaDePagamento;
  atual: number;
  mesAnterior: number;
  variacaoMesAnterior: number | null;
  anoAnterior: number;
  variacaoAnoAnterior: number | null;
}

export interface MesDeVendas {
  ano: number;
  mes: number;
  parcial: boolean;
  de: string;
  ate: string;
  total: number;
  quantidade: number;
  ticketMedio: number | null;
  diasComVenda: number;
  mediaPorDiaComVenda: number | null;
  melhorDia: TotalDoDia | null;
  recebidoCrediario: number;
  porDia: TotalDoDia[];
  porForma: TotalPorFormaDeVenda[];
  mesAnterior: Comparacao;
  mesmoMesAnoAnterior: Comparacao;
  formasComparadas: FormaComparada[];
}

export interface MesNoAno {
  mes: number;
  total: number;
  quantidade: number;
  parcial: boolean;
  futuro: boolean;
}

export interface AnoDeVendas {
  ano: number;
  total: number;
  quantidade: number;
  meses: MesNoAno[];
}

/** Resumo de um dia (sem a data, hoje). */
export function resumoDoDia(data?: string): Promise<ResumoDoDia> {
  return api.get<ResumoDoDia>('/api/relatorios/dashboard/dia' + (data ? '?data=' + data : ''));
}

export function resumoDeHoje(): Promise<ResumoDoDia> {
  return resumoDoDia();
}

export function resumoDoMes(ano: number, mes: number): Promise<MesDeVendas> {
  return api.get<MesDeVendas>(`/api/relatorios/dashboard/mes?ano=${ano}&mes=${mes}`);
}

export function resumoDoAno(ano: number): Promise<AnoDeVendas> {
  return api.get<AnoDeVendas>(`/api/relatorios/dashboard/ano?ano=${ano}`);
}

export interface ResumoDeVendas {
  quantidade: number;
  total: number;
  canceladas: number;
  totalCancelado: number;
}

export interface RelatorioDeVendas {
  de: string;
  ate: string;
  resumo: ResumoDeVendas;
  ticketMedio: number | null;
  porForma: TotalPorFormaDeVenda[];
  porUsuaria: { idUsuaria: number; nome: string; quantidade: number; total: number }[];
  porDia: TotalDoDia[];
}

export interface LinhaDoMovimento {
  tipo: 'VENDA' | 'RECEBIMENTO_CREDIARIO' | 'SUPRIMENTO' | 'SANGRIA' | 'ESTORNO_DE_RECEBIMENTO';
  descricao: string;
  forma: FormaDePagamento | null;
  destino: 'GAVETA' | 'MAQUINETA' | 'CONTA_CNPJ';
  quantidade: number;
  valor: number;
}

export interface MovimentoFinanceiro {
  de: string;
  ate: string;
  entradas: LinhaDoMovimento[];
  saidas: LinhaDoMovimento[];
  totalEntradas: number;
  totalSaidas: number;
  saldo: number;
  porDestino: { destino: 'GAVETA' | 'MAQUINETA' | 'CONTA_CNPJ'; entradas: number; saidas: number; saldo: number }[];
  vendidoNoCrediario: number;
}

export interface ContasAReceber {
  data: string;
  totalEmAberto: number;
  vencido: number;
  aVencer: number;
  parcelas: number;
  clientesDevendo: number;
  faixas: { faixa: 'A_VENCER' | 'ATE_30_DIAS' | 'DE_31_A_60_DIAS' | 'MAIS_DE_60_DIAS'; descricao: string; parcelas: number; valor: number }[];
}

const periodo = (de: string, ate: string) => new URLSearchParams({ de, ate }).toString();

export function relatorioDeVendas(de: string, ate: string): Promise<RelatorioDeVendas> {
  return api.get<RelatorioDeVendas>('/api/relatorios/vendas?' + periodo(de, ate));
}

export function movimentoFinanceiro(de: string, ate: string): Promise<MovimentoFinanceiro> {
  return api.get<MovimentoFinanceiro>('/api/relatorios/movimento?' + periodo(de, ate));
}

export function contasAReceber(): Promise<ContasAReceber> {
  return api.get<ContasAReceber>('/api/relatorios/contas-a-receber');
}
