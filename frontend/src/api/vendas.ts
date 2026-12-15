import type { DestinoDoDinheiro, FormaDePagamento } from './caixa';
import { api } from './cliente';
import type { ContaResumo } from './crediario';

export interface NovoPagamento {
  forma: FormaDePagamento;
  valor: number;
  parcelasNoCartao?: number;
}

export interface NovaVenda {
  valorTotal: number;
  descricao?: string;
  pagamentos: NovoPagamento[];
  dinheiroRecebido?: number;
  clienteId?: number;
  crediario?: { parcelas: number; primeiroVencimento?: string };
}

export interface PagamentoResumo {
  forma: FormaDePagamento;
  destino: DestinoDoDinheiro | null;
  valor: number;
  parcelasNoCartao: number | null;
}

export interface VendaResumo {
  id: number;
  sessaoCaixaId: number;
  registradaEm: string;
  registradaPor: number;
  valorTotal: number;
  descricao: string | null;
  clienteId: number | null;
  pagamentos: PagamentoResumo[];
  dinheiroRecebido: number | null;
  troco: number;
  situacao: 'CONCLUIDA' | 'CANCELADA';
  canceladaEm: string | null;
  motivoCancelamento: string | null;
  crediario: ContaResumo | null;
  devolvido: number;
  devolucoes: DevolucaoResumo[];
}

export type DestinoDaDevolucao = 'DINHEIRO' | 'CREDITO';

export interface DevolucaoResumo {
  id: number;
  vendaId: number;
  valor: number;
  motivo: string;
  destino: DestinoDaDevolucao;
  clienteId: number | null;
  registradaEm: string;
  registradaPor: number;
  /** Crédito da cliente depois da devolução (só na resposta da devolução em crédito). */
  saldoDeCredito: number | null;
}

export interface NovaDevolucao {
  valor: number;
  motivo: string;
  destino: DestinoDaDevolucao;
  /** Só no crédito de venda sem cliente: quem fica com o crédito. */
  clienteId?: number;
}

export function devolverVenda(vendaId: number, devolucao: NovaDevolucao): Promise<DevolucaoResumo> {
  return api.post<DevolucaoResumo>(`/api/vendas/${vendaId}/devolucoes`, devolucao);
}

export interface VendasDoDia {
  data: string;
  quantidade: number;
  totalVendido: number;
  vendas: VendaResumo[];
}

export interface DadosDaLoja {
  nomeDaLoja: string;
  razaoSocial: string | null;
  cnpj: string | null;
  endereco: string | null;
  telefone: string | null;
  rodapeDoComprovante: string | null;
}

export interface ComprovanteDeVenda {
  loja: DadosDaLoja;
  numero: number;
  data: string;
  atendidaPor: string;
  cliente: string | null;
  descricao: string | null;
  total: number;
  pagamentos: PagamentoResumo[];
  dinheiroRecebido: number | null;
  troco: number | null;
  parcelas: { numero: number; totalDeParcelas: number; vencimento: string; valor: number }[];
  cancelada: boolean;
  textoWhatsApp: string;
  linkWhatsApp: string | null;
}

export function registrarVenda(venda: NovaVenda): Promise<VendaResumo> {
  return api.post<VendaResumo>('/api/vendas', venda);
}

export function vendasDeHoje(): Promise<VendasDoDia> {
  return api.get<VendasDoDia>('/api/vendas');
}

export function comprovanteDaVenda(id: number): Promise<ComprovanteDeVenda> {
  return api.get<ComprovanteDeVenda>(`/api/vendas/${id}/comprovante`);
}

export function obterVenda(id: number): Promise<VendaResumo> {
  return api.get<VendaResumo>(`/api/vendas/${id}`);
}
