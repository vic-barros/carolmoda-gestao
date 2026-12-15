import type { FormaDePagamento } from './caixa';
import { api } from './cliente';
import type { DadosDaLoja } from './vendas';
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
  /** null quando a compra veio de uma ficha em papel */
  vendaId: number | null;
  clienteId: number;
  criadaEm: string;
  /** VENDA: lançada no sistema; PAPEL: importada das fichas em papel */
  origem: 'VENDA' | 'PAPEL';
  /** dia da compra (nas do papel, o que estava na ficha) */
  dataDaCompra: string;
  /** o que comprou, só nas compras do papel */
  descricao: string | null;
  valorTotal: number;
  intervaloDias: number | null;
  situacao: 'ABERTA' | 'QUITADA' | 'CANCELADA';
  saldo: number;
  parcelas: ParcelaResumo[];
}

export interface AbatimentoResumo {
  parcelaId: number;
  contaId: number;
  numeroDaParcela: number;
  vencimento: string;
  valor: number;
}

export interface RecebimentoResumo {
  id: number;
  clienteId: number;
  recebidoEm: string;
  recebidoPor: number;
  valor: number;
  forma: FormaDePagamento;
  dinheiroRecebido: number | null;
  troco: number | null;
  observacao: string | null;
  abatimentos: AbatimentoResumo[];
  estornadoEm: string | null;
  estornadoPor: number | null;
  motivoEstorno: string | null;
  saldoDevedor: number | null;
}

export interface ExtratoDaCliente {
  cliente: ClienteResumo;
  saldoDevedor: number;
  totalVencido: number;
  contas: ContaResumo[];
  recebimentos: RecebimentoResumo[];
}

export interface MembroDaFamilia {
  cliente: ClienteResumo;
  saldoDevedor: number;
  totalVencido: number;
}

export interface FamiliaResumo {
  id: number;
  nome: string;
  criadaEm: string;
  saldoDevedor: number;
  totalVencido: number;
  membros: MembroDaFamilia[];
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

export function estornarRecebimento(id: number, motivo: string): Promise<RecebimentoResumo> {
  return api.post<RecebimentoResumo>(`/api/crediario/recebimentos/${id}/estornar`, { motivo });
}

export interface NovoRecebimento {
  valor: number;
  forma: FormaDePagamento;
  dinheiroRecebido?: number;
  observacao?: string;
  /** A compra que a cliente quer pagar; sem ela, abate a parcela que vence primeiro. */
  contaId?: number;
}

export function receberPagamento(clienteId: number, recebimento: NovoRecebimento): Promise<RecebimentoResumo> {
  return api.post<RecebimentoResumo>(`/api/crediario/clientes/${clienteId}/recebimentos`, recebimento);
}

export interface ReciboDePagamento {
  loja: DadosDaLoja;
  numero: number;
  data: string;
  recebidoPor: string;
  clienteId: number;
  cliente: string;
  valor: number;
  forma: FormaDePagamento;
  dinheiroRecebido: number | null;
  troco: number | null;
  abatimentos: { numero: number; totalDeParcelas: number; dataDaCompra: string; vencimento: string; valor: number }[];
  emitidoEm: string;
  saldoDevedor: number;
  proximoVencimento: string | null;
  valorDoProximoVencimento: number | null;
  estornado: boolean;
  textoWhatsApp: string;
  linkWhatsApp: string | null;
}

export function reciboDoPagamento(id: number): Promise<ReciboDePagamento> {
  return api.get<ReciboDePagamento>(`/api/crediario/recebimentos/${id}/recibo`);
}

export function buscarFamilias(busca: string): Promise<FamiliaResumo[]> {
  return api.get<FamiliaResumo[]>('/api/crediario/familias?' + new URLSearchParams({ busca }));
}

export function criarFamilia(nome: string, clientes: number[] = []): Promise<FamiliaResumo> {
  return api.post<FamiliaResumo>('/api/crediario/familias', { nome, clientes });
}

export function renomearFamilia(id: number, nome: string): Promise<FamiliaResumo> {
  return api.put<FamiliaResumo>(`/api/crediario/familias/${id}`, { nome });
}

export function incluirNaFamilia(id: number, clienteId: number): Promise<FamiliaResumo> {
  return api.post<FamiliaResumo>(`/api/crediario/familias/${id}/membros/${clienteId}`);
}

export function retirarDaFamilia(id: number, clienteId: number): Promise<FamiliaResumo> {
  return api.post<FamiliaResumo>(`/api/crediario/familias/${id}/membros/${clienteId}/remover`);
}

export interface MovimentoDoCredito {
  id: number;
  em: string;
  tipo: 'DEVOLUCAO' | 'USO_EM_VENDA' | 'USO_EM_PAGAMENTO' | 'VENDA_CANCELADA' | 'PAGAMENTO_ESTORNADO';
  descricao: string;
  /** positivo quando entrou crédito, negativo quando foi usado */
  valor: number;
  vendaId: number | null;
  recebimentoId: number | null;
  registradoPor: number;
}

export interface CreditoDaCliente {
  clienteId: number;
  saldo: number;
  movimentos: MovimentoDoCredito[];
}

export function creditoDaCliente(clienteId: number): Promise<CreditoDaCliente> {
  return api.get<CreditoDaCliente>(`/api/crediario/clientes/${clienteId}/credito`);
}
