import { api, prepararCsrf } from './cliente';

/** Igual ao UsuariaLogada do backend. */
export interface UsuariaLogada {
  id: number;
  nome: string;
  login: string;
}

export async function entrar(login: string, senha: string): Promise<UsuariaLogada> {
  await prepararCsrf();
  return api.post<UsuariaLogada>('/api/auth/login', { login, senha });
}

export function sair(): Promise<void> {
  return api.post<void>('/api/auth/logout');
}

/** A usuária da sessão atual, ou erro 401 se ninguém entrou. */
export function quemEstaLogada(): Promise<UsuariaLogada> {
  return api.get<UsuariaLogada>('/api/auth/eu');
}
