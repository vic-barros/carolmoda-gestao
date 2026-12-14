import { createBrowserRouter, RouterProvider } from 'react-router';

import { Layout } from './componentes/Layout';
import { EmConstrucao } from './paginas/EmConstrucao';
import { Login } from './paginas/Login';
import { NaoEncontrada } from './paginas/NaoEncontrada';
import { SessaoProvider } from './sessao/Sessao';

/** As telas da fase 1. Cada EmConstrucao vira a tela de verdade num PR próprio. */
const rotas = createBrowserRouter([
  { path: '/login', element: <Login /> },
  {
    element: <Layout />,
    children: [
      { path: '/', element: <EmConstrucao titulo="Início" /> },
      { path: '/venda', element: <EmConstrucao titulo="Lançar venda" /> },
      { path: '/caixa', element: <EmConstrucao titulo="Caixa" /> },
      { path: '/caixa/fechar', element: <EmConstrucao titulo="Fechar caixa" /> },
      { path: '/crediario', element: <EmConstrucao titulo="Crediário" /> },
      { path: '/clientes', element: <EmConstrucao titulo="Clientes" /> },
      { path: '/clientes/:id', element: <EmConstrucao titulo="Ficha da cliente" /> },
      { path: '/clientes/:id/receber', element: <EmConstrucao titulo="Receber pagamento" /> },
      { path: '/familias', element: <EmConstrucao titulo="Famílias" /> },
      { path: '/relatorios', element: <EmConstrucao titulo="Relatórios" /> },
      { path: '/configuracoes', element: <EmConstrucao titulo="Configurações" /> },
      { path: '/configuracoes/importar', element: <EmConstrucao titulo="Importar fichas do papel" /> },
      { path: '*', element: <NaoEncontrada /> },
    ],
  },
]);

export function App() {
  return (
    <SessaoProvider>
      <RouterProvider router={rotas} />
    </SessaoProvider>
  );
}
