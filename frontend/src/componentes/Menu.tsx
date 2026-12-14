import {
  ChartColumn,
  HandCoins,
  House,
  LogOut,
  Receipt,
  Settings,
  Users,
  UsersRound,
  Wallet,
  type LucideIcon,
} from 'lucide-react';
import { NavLink } from 'react-router';

import logo from '../assets/logo.png';
import { useSessao } from '../sessao/Sessao';
import './Menu.css';

const ITENS: { caminho: string; nome: string; icone: LucideIcon }[] = [
  { caminho: '/', nome: 'Início', icone: House },
  { caminho: '/venda', nome: 'Lançar venda', icone: Receipt },
  { caminho: '/caixa', nome: 'Caixa', icone: Wallet },
  { caminho: '/crediario', nome: 'Crediário', icone: HandCoins },
  { caminho: '/clientes', nome: 'Clientes', icone: Users },
  { caminho: '/familias', nome: 'Famílias', icone: UsersRound },
  { caminho: '/relatorios', nome: 'Relatórios', icone: ChartColumn },
  { caminho: '/configuracoes', nome: 'Configurações', icone: Settings },
];

/** Menu lateral de todas as telas (componente "Menu" do protótipo). */
export function Menu() {
  const { usuaria, sair } = useSessao();

  return (
    <aside className="menu">
      <div className="menu-marca">
        <img src={logo} alt="Logo By Carol" />
        <div>
          <span className="menu-loja">Carol Moda</span>
          <span className="ajuda">Gestão da loja</span>
        </div>
      </div>
      <nav aria-label="Menu principal" className="menu-itens">
        {ITENS.map(({ caminho, nome, icone: Icone }) => (
          <NavLink key={caminho} to={caminho} end={caminho === '/'} className="nav">
            <Icone size={18} strokeWidth={1.75} aria-hidden="true" />
            {nome}
          </NavLink>
        ))}
      </nav>
      <div className="menu-rodape">
        <span className="menu-usuaria">{usuaria?.nome}</span>
        <button type="button" className="menu-sair" aria-label="Sair" onClick={sair}>
          <LogOut size={18} strokeWidth={1.75} aria-hidden="true" />
        </button>
      </div>
    </aside>
  );
}
