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
  /** Versão do cadastro; a edição manda de volta ao salvar (se outra pessoa salvou antes, o sistema avisa). */
  versao: number;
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

export interface ClienteNaLista {
  cliente: ClienteResumo;
  familia: string | null;
  saldoDevedor: number;
  totalVencido: number;
}

export interface ListaDeClientes {
  ativas: number;
  comSaldo: number;
  clientes: Pagina<ClienteNaLista>;
}

/** O que a tela manda para cadastrar ou alterar (FormularioDaCliente no backend). */
export interface FormularioDaCliente {
  nome: string;
  telefone: string;
  cpf?: string;
  endereco?: string;
  observacoes?: string;
  /** Só na edição: a versão que a tela carregou. */
  versao?: number;
}

export function listarClientes(busca: string, incluirInativas: boolean, pagina: number, tamanho = 20): Promise<ListaDeClientes> {
  const parametros = new URLSearchParams({ busca, incluirInativas: String(incluirInativas), pagina: String(pagina), tamanho: String(tamanho) });
  return api.get<ListaDeClientes>('/api/clientes/lista?' + parametros);
}

export function cadastrarCliente(dados: FormularioDaCliente): Promise<ClienteResumo> {
  return api.post<ClienteResumo>('/api/clientes', dados);
}

export function alterarCliente(id: number, dados: FormularioDaCliente): Promise<ClienteResumo> {
  return api.put<ClienteResumo>(`/api/clientes/${id}`, dados);
}

export function inativarCliente(id: number): Promise<void> {
  return api.post<void>(`/api/clientes/${id}/inativar`);
}

export function reativarCliente(id: number): Promise<void> {
  return api.post<void>(`/api/clientes/${id}/reativar`);
}

export function obterCliente(id: number): Promise<ClienteResumo> {
  return api.get<ClienteResumo>(`/api/clientes/${id}`);
}
