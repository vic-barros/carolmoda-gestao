import { api } from './cliente';

/** Endereços dos arquivos do movimento (RF32). O navegador baixa direto, com a sessão de quem está logada. */
export function enderecoDoMovimento(formato: 'pdf' | 'xlsx', de: string, ate: string): string {
  return `/api/relatorios/movimento.${formato}?` + new URLSearchParams({ de, ate });
}


/** Só os campos do resumo do dia que as telas usam por enquanto (DiaDeVendas no backend). */
export interface ResumoDoDia {
  data: string;
  totalVendido: number;
  quantidade: number;
  recebidoCrediario: number;
  pagamentosDeCrediario: number;
}

export function resumoDeHoje(): Promise<ResumoDoDia> {
  return api.get<ResumoDoDia>('/api/relatorios/dashboard/dia');
}
