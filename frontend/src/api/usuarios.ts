import { useEffect, useState } from 'react';

import { api } from './cliente';

export interface UsuarioResumo {
  id: number;
  nome: string;
  login: string;
  ativo: boolean;
  criadoEm: string;
}

export function listarUsuarias(): Promise<UsuarioResumo[]> {
  return api.get<UsuarioResumo[]>('/api/usuarios');
}

/** Nome de cada usuária pelo id, para mostrar quem registrou cada coisa. */
export function useNomesDasUsuarias(): (id: number | null | undefined) => string {
  const [nomes, setNomes] = useState<Map<number, string>>(new Map());
  useEffect(() => {
    listarUsuarias()
      .then((lista) => setNomes(new Map(lista.map((u) => [u.id, u.nome]))))
      .catch(() => {});
  }, []);
  return (id) => (id == null ? '' : (nomes.get(id) ?? ''));
}

export function criarUsuaria(nome: string, login: string, senha: string): Promise<UsuarioResumo> {
  return api.post<UsuarioResumo>('/api/usuarios', { nome, login, senha });
}

export function redefinirSenha(id: number, novaSenha: string): Promise<void> {
  return api.put<void>(`/api/usuarios/${id}/senha`, { novaSenha });
}

export function trocarMinhaSenha(senhaAtual: string, novaSenha: string): Promise<void> {
  return api.put<void>('/api/usuarios/minha-senha', { senhaAtual, novaSenha });
}

export function desativarUsuaria(id: number): Promise<void> {
  return api.post<void>(`/api/usuarios/${id}/desativar`);
}

export function ativarUsuaria(id: number): Promise<void> {
  return api.post<void>(`/api/usuarios/${id}/ativar`);
}
