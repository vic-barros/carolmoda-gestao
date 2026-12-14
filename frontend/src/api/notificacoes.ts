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
