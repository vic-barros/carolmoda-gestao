import { createBrowserRouter, RouterProvider } from 'react-router';

import { Layout } from './componentes/Layout';
import { Caixa } from './paginas/Caixa';
import { Clientes } from './paginas/Clientes';
import { Crediario } from './paginas/Crediario';
import { ComprovanteVenda } from './paginas/ComprovanteVenda';
import { EmConstrucao } from './paginas/EmConstrucao';
import { Familias } from './paginas/Familias';
import { FecharCaixa } from './paginas/FecharCaixa';
import { FichaDaCliente } from './paginas/FichaDaCliente';
import { Inicio } from './paginas/Inicio';
import { LancarVenda } from './paginas/LancarVenda';
import { Login } from './paginas/Login';
import { NaoEncontrada } from './paginas/NaoEncontrada';
import { Configuracoes } from './paginas/Configuracoes';
import { ReceberPagamento } from './paginas/ReceberPagamento';
import { ReciboPagamento } from './paginas/ReciboPagamento';
import { Relatorios } from './paginas/Relatorios';
import { SessaoProvider } from './sessao/Sessao';

/** As telas da fase 1. Cada EmConstrucao vira a tela de verdade num PR próprio. */
const rotas = createBrowserRouter([
  { path: '/login', element: <Login /> },
  {
    element: <Layout />,
    children: [
      { path: '/', element: <Inicio /> },
      { path: '/venda', element: <LancarVenda /> },
      { path: '/vendas/:id', element: <ComprovanteVenda /> },
      { path: '/caixa', element: <Caixa /> },
      { path: '/caixa/fechar', element: <FecharCaixa /> },
      { path: '/crediario', element: <Crediario /> },
      { path: '/clientes', element: <Clientes /> },
      { path: '/clientes/:id', element: <FichaDaCliente /> },
      { path: '/clientes/:id/receber', element: <ReceberPagamento /> },
      { path: '/recebimentos/:id', element: <ReciboPagamento /> },
      { path: '/familias', element: <Familias /> },
      { path: '/familias/:id', element: <Familias /> },
      { path: '/relatorios', element: <Relatorios /> },
      { path: '/configuracoes', element: <Configuracoes /> },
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
