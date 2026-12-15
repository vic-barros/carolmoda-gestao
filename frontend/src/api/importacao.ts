import { api } from './cliente';

/** Um problema numa linha da planilha. linha null: vale para a planilha toda. */
export interface ErroDeLinha {
  linha: number | null;
  coluna: string | null;
  mensagem: string;
}

export interface FichaConferida {
  nome: string;
  telefone: string;
  cpf: string | null;
  familia: string | null;
  familiaNova: boolean;
  /** cliente já cadastrada que recebe as compras; null quando vai ser cadastrada */
  clienteId: number | null;
  nomeNoSistema: string | null;
  linhas: number[];
  compras: number;
  valorEmAberto: number;
  vencido: number;
  proximoVencimento: string | null;
  avisos: string[];
  temErro: boolean;
}

export interface ConferenciaDaImportacao {
  arquivo: string;
  podeImportar: boolean;
  linhas: number;
  compras: number;
  valorTotal: number;
  valorVencido: number;
  clientesNovas: number;
  clientesExistentes: number;
  familiasNovas: number;
  erros: ErroDeLinha[];
  fichas: FichaConferida[];
}

export interface ImportacaoResumo {
  id: number;
  arquivo: string;
  linhas: number;
  clientesNovas: number;
  clientesExistentes: number;
  familiasNovas: number;
  compras: number;
  valorTotal: number;
  importadaEm: string;
  importadaPor: number;
}

export const ENDERECO_DA_PLANILHA_MODELO = '/api/importacao/modelo.xlsx';

/** Lê e confere a planilha, sem gravar nada. */
export function conferirPlanilha(arquivo: File): Promise<ConferenciaDaImportacao> {
  return api.enviarArquivo<ConferenciaDaImportacao>('/api/importacao/conferencia', 'arquivo', arquivo);
}

/** Confere de novo e grava tudo (ou nada). */
export function importarPlanilha(arquivo: File): Promise<ImportacaoResumo> {
  return api.enviarArquivo<ImportacaoResumo>('/api/importacao', 'arquivo', arquivo);
}

export function listarImportacoes(): Promise<ImportacaoResumo[]> {
  return api.get<ImportacaoResumo[]>('/api/importacao');
}
