import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

import { entrar, quemEstaLogada, sair, type UsuariaLogada } from '../api/autenticacao';
import { quandoPerderSessao } from '../api/cliente';

interface Sessao {
  /** undefined enquanto confere se já existe sessão; null quando ninguém entrou. */
  usuaria: UsuariaLogada | null | undefined;
  entrar: (login: string, senha: string) => Promise<void>;
  sair: () => Promise<void>;
}

const ContextoDaSessao = createContext<Sessao | null>(null);

/** Guarda quem está logada e reage quando a sessão expira (o backend responde 401). */
export function SessaoProvider({ children }: { children: ReactNode }) {
  const [usuaria, setUsuaria] = useState<UsuariaLogada | null | undefined>(undefined);

  useEffect(() => {
    quandoPerderSessao(() => setUsuaria(null));
    quemEstaLogada()
      .then(setUsuaria)
      .catch(() => setUsuaria(null));
  }, []);

  const fazerLogin = useCallback(async (login: string, senha: string) => {
    setUsuaria(await entrar(login, senha));
  }, []);

  const fazerLogout = useCallback(async () => {
    try {
      await sair();
    } finally {
      setUsuaria(null);
    }
  }, []);

  const valor = useMemo(() => ({ usuaria, entrar: fazerLogin, sair: fazerLogout }), [usuaria, fazerLogin, fazerLogout]);
  return <ContextoDaSessao.Provider value={valor}>{children}</ContextoDaSessao.Provider>;
}

export function useSessao(): Sessao {
  const sessao = useContext(ContextoDaSessao);
  if (!sessao) {
    throw new Error('useSessao precisa estar dentro do SessaoProvider');
  }
  return sessao;
}
