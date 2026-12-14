import { Navigate, Outlet, useLocation } from 'react-router';

import { useSessao } from '../sessao/Sessao';
import { Menu } from './Menu';
import './Layout.css';

/** Telas com menu lateral. Sem sessão, manda para o login e volta para cá depois de entrar. */
export function Layout() {
  const { usuaria } = useSessao();
  const local = useLocation();

  if (usuaria === undefined) {
    return <div className="carregando" role="status">Carregando…</div>;
  }
  if (usuaria === null) {
    return <Navigate to="/login" replace state={{ voltarPara: local.pathname }} />;
  }
  return (
    <div className="layout">
      <Menu />
      <main className="conteudo">
        <Outlet />
      </main>
    </div>
  );
}
