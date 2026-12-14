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
