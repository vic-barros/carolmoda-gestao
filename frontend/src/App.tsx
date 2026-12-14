import { createBrowserRouter, RouterProvider } from 'react-router';

import { Layout } from './componentes/Layout';
import { Caixa } from './paginas/Caixa';
import { EmConstrucao } from './paginas/EmConstrucao';
import { FecharCaixa } from './paginas/FecharCaixa';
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
      { path: '/caixa', element: <Caixa /> },
      { path: '/caixa/fechar', element: <FecharCaixa /> },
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
