import type { ReactNode } from 'react';

import type { DadosDaLoja } from '../api/vendas';
import logo from '../assets/logo.png';
import { cnpj, telefone } from '../util/formato';
import './Recibo80mm.css';

/**
 * Papel de 80 mm (comprovante de venda, recibo de parcela). Na impressão só ele aparece:
 * o restante da tela fica escondido pelo CSS de impressão.
 */
export function Recibo80mm({ loja, titulo, cancelado, children }: { loja: DadosDaLoja; titulo: string; cancelado?: boolean; children: ReactNode }) {
  return (
    <article className="recibo" aria-label={titulo}>
      <header className="recibo-loja">
        <img src={logo} alt="" />
        <strong>{loja.nomeDaLoja.toUpperCase()}</strong>
        {loja.razaoSocial && <span>{loja.razaoSocial}</span>}
        {loja.cnpj && <span>CNPJ {cnpj(loja.cnpj)}</span>}
        {loja.endereco && <span>{loja.endereco}</span>}
        {loja.telefone && <span>{telefone(loja.telefone)}</span>}
      </header>
      <hr />
      <strong className="recibo-titulo">{titulo}</strong>
      {cancelado && <strong className="recibo-titulo">*** VENDA CANCELADA ***</strong>}
      {children}
      <hr />
      {loja.rodapeDoComprovante && <span className="recibo-centro">{loja.rodapeDoComprovante}</span>}
      <strong className="recibo-centro">NÃO É DOCUMENTO FISCAL</strong>
    </article>
  );
}

export function LinhaDoRecibo({ nome, valor, forte }: { nome: ReactNode; valor: ReactNode; forte?: boolean }) {
  return (
    <div className={'recibo-linha' + (forte ? ' recibo-forte' : '')}>
      <span>{nome}</span>
      <span>{valor}</span>
    </div>
  );
}
