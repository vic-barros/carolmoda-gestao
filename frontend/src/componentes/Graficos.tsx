import { ArrowDownRight, ArrowUpRight, Minus } from 'lucide-react';
import { useState } from 'react';

import { reais, reaisCurto } from '../util/formato';
import './Graficos.css';

export interface Barra {
  chave: string;
  /** Texto embaixo da barra (dia, mês). */
  rotulo: string;
  valor: number;
  /** Texto da dica ao passar o mouse, ex.: "Seg, 14/12 · 12 vendas". */
  dica: string;
  destaque?: boolean;
  /** Dia sem barra de propósito (ex.: domingo, loja fechada) ou mês futuro. */
  apagada?: boolean;
  aoClicar?: () => void;
}

/** Arredonda o topo do eixo para um número redondo (100, 200, 500, 1000…). */
function topoDoEixo(maximo: number): number {
  if (maximo <= 0) return 100;
  const potencia = Math.pow(10, Math.floor(Math.log10(maximo)));
  for (const m of [1, 2, 2.5, 5, 10]) {
    if (m * potencia >= maximo) return m * potencia;
  }
  return 10 * potencia;
}

/**
 * Colunas de uma série só (vendas por dia, por mês), com eixo de 3 linhas, dica ao passar o mouse e,
 * para leitor de tela, a mesma informação numa tabela escondida.
 */
export function BarrasVerticais({ barras, titulo, altura = 180 }: { barras: Barra[]; titulo: string; altura?: number }) {
  const [ativa, setAtiva] = useState<string | null>(null);
  const topo = topoDoEixo(Math.max(0, ...barras.map((b) => b.valor)));
  const linhas = [topo, topo / 2, 0];
  return (
    <div className="grafico">
      <div className="grafico-area" style={{ height: altura }}>
        <div className="grafico-eixo" aria-hidden="true">
          {linhas.map((v) => (
            <div key={v} className="grafico-linha" style={{ bottom: `${(v / topo) * 100}%` }}>
              <span>{reaisCurto(v)}</span>
            </div>
          ))}
        </div>
        <div className="grafico-colunas" aria-hidden="true">
          {barras.map((b) => {
            const altura = b.valor > 0 ? Math.max(2, (b.valor / topo) * 100) : 0;
            return (
              <div
                key={b.chave}
                className={'grafico-coluna' + (b.aoClicar ? ' grafico-clicavel' : '')}
                onMouseEnter={() => setAtiva(b.chave)}
                onMouseLeave={() => setAtiva(null)}
                onClick={b.aoClicar}
              >
                {!b.apagada && (
                  <div className={'grafico-barra' + (b.destaque ? ' grafico-destaque' : '')} style={{ height: `${altura}%` }} />
                )}
                {ativa === b.chave && (
                  <div className="grafico-dica" style={{ bottom: `calc(${altura}% + 8px)` }}>
                    <strong>{reais(b.valor)}</strong>
                    <span>{b.dica}</span>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
      <div className="grafico-rotulos" aria-hidden="true">
        {barras.map((b) => (
          <span key={b.chave} className={b.destaque ? 'grafico-rotulo-destaque' : ''}>
            {b.rotulo}
          </span>
        ))}
      </div>
      <table className="so-leitor">
        <caption>{titulo}</caption>
        <tbody>
          {barras.map((b) => (
            <tr key={b.chave}>
              <th scope="row">{b.dica}</th>
              <td>{reais(b.valor)}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {barras.some((b) => b.aoClicar) && (
        <div className="so-leitor">
          {barras
            .filter((b) => b.aoClicar)
            .map((b) => (
              <button key={b.chave} type="button" onClick={b.aoClicar}>
                Ver {b.dica}
              </button>
            ))}
        </div>
      )}
    </div>
  );
}

/** Barras deitadas (por forma de pagamento): rótulo, barra proporcional ao maior e o valor. */
export function BarrasHorizontais({ itens }: { itens: { rotulo: string; valor: number; detalhe?: string }[] }) {
  const maior = Math.max(0, ...itens.map((i) => i.valor));
  if (itens.length === 0) return <p className="ajuda grafico-vazio">Nenhuma venda.</p>;
  return (
    <ul className="grafico-horizontal">
      {itens.map((i) => (
        <li key={i.rotulo}>
          <span className="grafico-h-rotulo">{i.rotulo}</span>
          <div className="grafico-h-trilho" aria-hidden="true">
            <div className="grafico-h-barra" style={{ width: maior > 0 ? `${Math.max(1, (i.valor / maior) * 100)}%` : 0 }} />
          </div>
          <span className="grafico-h-valor">
            {reais(i.valor)}
            {i.detalhe && <span className="ajuda"> · {i.detalhe}</span>}
          </span>
        </li>
      ))}
    </ul>
  );
}

/** Variação em %, com seta e sinal (a cor só reforça). Sem base de comparação, mostra "—". */
export function Variacao({ valor, sufixo }: { valor: number | null; sufixo?: string }) {
  if (valor === null) return <span className="variacao variacao-neutra">— {sufixo && <span>{sufixo}</span>}</span>;
  const texto = `${valor > 0 ? '+' : valor < 0 ? '−' : ''}${Math.abs(valor).toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%`;
  const Icone = valor > 0 ? ArrowUpRight : valor < 0 ? ArrowDownRight : Minus;
  return (
    <span className={'variacao ' + (valor > 0 ? 'variacao-alta' : valor < 0 ? 'variacao-baixa' : 'variacao-neutra')}>
      <Icone size={14} aria-hidden="true" />
      {texto}
      {sufixo && <span> {sufixo}</span>}
    </span>
  );
}
