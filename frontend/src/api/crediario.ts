import { api } from './cliente';
import type { ClienteResumo } from './clientes';

export type SituacaoDaParcela = 'PAGA' | 'VENCIDA' | 'VENCE_HOJE' | 'A_VENCER' | 'CANCELADA';

export interface ParcelaSimulada {
  numero: number;
  vencimento: string;
  valor: number;
}

export interface ParcelaResumo {
  id: number;
  numero: number;
  vencimento: string;
  valor: number;
  pago: number;
  saldo: number;
  situacao: SituacaoDaParcela;
  diasDeAtraso: number;
}

export interface ContaResumo {
  id: number;
  vendaId: number;
  clienteId: number;
  criadaEm: string;
  valorTotal: number;
  intervaloDias: number | null;
  situacao: 'ABERTA' | 'QUITADA' | 'CANCELADA';
  saldo: number;
  parcelas: ParcelaResumo[];
}

/** Só a parte do extrato que as telas usam por enquanto. */
export interface ExtratoDaCliente {
  cliente: ClienteResumo;
  saldoDevedor: number;
  totalVencido: number;
  contas: ContaResumo[];
}

export interface FamiliaResumo {
  id: number;
  nome: string;
  saldoDevedor: number;
  totalVencido: number;
}

export function simularCrediario(valor: number, parcelas: number, primeiroVencimento?: string): Promise<ParcelaSimulada[]> {
  const parametros = new URLSearchParams({ valor: valor.toFixed(2), parcelas: String(parcelas) });
  if (primeiroVencimento) parametros.set('primeiroVencimento', primeiroVencimento);
  return api.get<ParcelaSimulada[]>('/api/crediario/simulacao?' + parametros);
}

export function extratoDaCliente(clienteId: number): Promise<ExtratoDaCliente> {
  return api.get<ExtratoDaCliente>(`/api/crediario/clientes/${clienteId}/extrato`);
}

export function obterFamilia(id: number): Promise<FamiliaResumo> {
  return api.get<FamiliaResumo>(`/api/crediario/familias/${id}`);
}
