import { api } from './cliente';

/** Igual ao ClienteResumo do backend. CPF e telefone vêm só com os dígitos. */
export interface ClienteResumo {
  id: number;
  nome: string;
  cpf: string | null;
  telefone: string;
  endereco: string | null;
  observacoes: string | null;
  ativo: boolean;
  criadoEm: string;
  familiaId: number | null;
}

export interface Pagina<T> {
  itens: T[];
  pagina: number;
  tamanho: number;
  total: number;
  totalDePaginas: number;
}

export function buscarClientes(busca: string, tamanho = 8): Promise<Pagina<ClienteResumo>> {
  const parametros = new URLSearchParams({ busca, tamanho: String(tamanho) });
  return api.get<Pagina<ClienteResumo>>('/api/clientes?' + parametros);
}
