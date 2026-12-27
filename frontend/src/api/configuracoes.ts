import { api } from './cliente';

/** Igual ao ConfiguracaoDaLoja do backend. CNPJ e telefone vêm só com os dígitos. */
export interface ConfiguracaoDaLoja {
  nomeDaLoja: string;
  razaoSocial: string | null;
  cnpj: string | null;
  endereco: string | null;
  telefone: string | null;
  chavePix: string | null;
  diasDeAntecedencia: number;
  textoLembreteAVencer: string;
  textoLembreteVencida: string;
  rodapeDoComprovante: string | null;
  /** Até quantos dias depois da compra dá para trocar ou devolver. */
  prazoTrocaDias: number;
  atualizadaEm: string | null;
  atualizadaPor: number | null;
  /** Versão das configurações; volta ao salvar, para não apagar o que outra pessoa salvou nesse meio-tempo. */
  versao: number;
}

export type NovaConfiguracaoDaLoja = Omit<ConfiguracaoDaLoja, 'atualizadaEm' | 'atualizadaPor'>;

export function obterConfiguracao(): Promise<ConfiguracaoDaLoja> {
  return api.get<ConfiguracaoDaLoja>('/api/configuracoes');
}

export function salvarConfiguracao(nova: NovaConfiguracaoDaLoja): Promise<ConfiguracaoDaLoja> {
  return api.put<ConfiguracaoDaLoja>('/api/configuracoes', nova);
}

export type SituacaoDaCopia = 'OK' | 'NAO_CONFIGURADA' | 'PASTA_INDISPONIVEL' | 'FALHOU';
export type MotivoDoBackup = 'FECHAMENTO_DO_CAIXA' | 'INICIALIZACAO' | 'MANUAL';

export interface BackupResumo {
  id: number;
  motivo: MotivoDoBackup;
  situacao: 'SUCESSO' | 'FALHA' | string;
  iniciadoEm: string;
  concluidoEm: string | null;
  arquivo: string | null;
  tamanhoBytes: number | null;
  copiaNuvem: SituacaoDaCopia;
  copiaHd: SituacaoDaCopia;
  erro: string | null;
  solicitadoPor: number | null;
}

export interface SituacaoDoBackup {
  emDia: boolean;
  ultimoComSucesso: BackupResumo | null;
  pasta: string;
  pastaNuvem: string | null;
  nuvemDisponivel: boolean;
  pastaHd: string | null;
  hdDisponivel: boolean;
  recentes: BackupResumo[];
}

export function situacaoDoBackup(): Promise<SituacaoDoBackup> {
  return api.get<SituacaoDoBackup>('/api/backups');
}

export function fazerBackup(): Promise<BackupResumo> {
  return api.post<BackupResumo>('/api/backups');
}
