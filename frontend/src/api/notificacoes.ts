import { api } from './cliente';

/** Igual ao ContadorDeAvisos do backend. */
export interface ContadorDeAvisos {
  total: number;
  vencidas: number;
  vencemHoje: number;
  aVencer: number;
}

export function buscarContador(): Promise<ContadorDeAvisos> {
  return api.get<ContadorDeAvisos>('/api/notificacoes/contador');
}

export type SituacaoDoAviso = 'VENCIDA' | 'VENCE_HOJE' | 'A_VENCER';

/** Igual ao AvisoDeParcela do backend: a parcela e o lembrete pronto para o WhatsApp. */
export interface AvisoDeParcela {
  parcelaId: number;
  contaId: number;
  clienteId: number;
  nomeDaCliente: string;
  telefone: string;
  numero: number;
  totalDeParcelas: number;
  vencimento: string;
  saldo: number;
  situacao: SituacaoDoAviso;
  diasDeAtraso: number;
  diasParaVencer: number;
  ultimoLembreteEm: string | null;
  mensagem: string;
  linkWhatsApp: string;
}

export interface PainelDeVencimentos {
  data: string;
  diasDeAntecedencia: number;
  vencidas: AvisoDeParcela[];
  vencemHoje: AvisoDeParcela[];
  aVencer: AvisoDeParcela[];
  totalVencido: number;
  totalVenceHoje: number;
  totalAVencer: number;
  contador: ContadorDeAvisos;
}

export function buscarPainel(): Promise<PainelDeVencimentos> {
  return api.get<PainelDeVencimentos>('/api/notificacoes/painel');
}

/** Registra que o lembrete foi aberto no WhatsApp (a mensagem em si a usuária envia por lá). */
export function registrarLembrete(parcelaId: number): Promise<void> {
  return api.post<void>(`/api/notificacoes/lembretes/parcelas/${parcelaId}`);
}
