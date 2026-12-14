import { FileSpreadsheet, FileText } from 'lucide-react';
import { useState } from 'react';

import { enderecoDoMovimento } from '../api/relatorios';
import './ExportarMovimento.css';

type Atalho = 'hoje' | 'ontem' | 'semana' | 'mes' | 'mesPassado' | 'escolher';

const ATALHOS: { id: Atalho; nome: string }[] = [
  { id: 'hoje', nome: 'Hoje' },
  { id: 'ontem', nome: 'Ontem' },
  { id: 'semana', nome: 'Últimos 7 dias' },
  { id: 'mes', nome: 'Este mês' },
  { id: 'mesPassado', nome: 'Mês passado' },
  { id: 'escolher', nome: 'Escolher datas' },
];

/** Data local no formato do backend ("2026-12-14"), sem passar pelo fuso UTC. */
function iso(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const dia = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${dia}`;
}

function periodo(atalho: Atalho): [string, string] {
  const hoje = new Date();
  const dias = (n: number) => new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate() - n);
  switch (atalho) {
    case 'ontem':
      return [iso(dias(1)), iso(dias(1))];
    case 'semana':
      return [iso(dias(6)), iso(hoje)];
    case 'mes':
      return [iso(new Date(hoje.getFullYear(), hoje.getMonth(), 1)), iso(hoje)];
    case 'mesPassado':
      return [iso(new Date(hoje.getFullYear(), hoje.getMonth() - 1, 1)), iso(new Date(hoje.getFullYear(), hoje.getMonth(), 0))];
    default:
      return [iso(hoje), iso(hoje)];
  }
}

/** Baixa o movimento em PDF ou Excel: cada dia com os totais e a lista de lançamentos, e o total do período. */
export function ExportarMovimento() {
  const [atalho, setAtalho] = useState<Atalho>('hoje');
  const [de, setDe] = useState(periodo('hoje')[0]);
  const [ate, setAte] = useState(periodo('hoje')[1]);

  function escolher(novo: Atalho) {
    setAtalho(novo);
    if (novo !== 'escolher') {
      const [inicio, fim] = periodo(novo);
      setDe(inicio);
      setAte(fim);
    }
  }

  const invalido = !de || !ate || ate < de;
  return (
    <section className="cartao exportar">
      <div>
        <h2>Exportar movimento</h2>
        <p className="ajuda">
          Cada dia com os totais por forma de pagamento e a lista de vendas, pagamentos de crediário, sangrias e suprimentos.
          No final, o total do período.
        </p>
      </div>
      <div className="segmentado exportar-atalhos" role="group" aria-label="Período">
        {ATALHOS.map((a) => (
          <button key={a.id} type="button" aria-pressed={atalho === a.id} onClick={() => escolher(a.id)}>
            {a.nome}
          </button>
        ))}
      </div>
      <div className="exportar-datas">
        <div className="campo-grupo">
          <label className="rotulo" htmlFor="exportar-de">
            De
          </label>
          <input
            id="exportar-de"
            type="date"
            className="campo"
            value={de}
            onChange={(e) => {
              setDe(e.target.value);
              setAtalho('escolher');
            }}
          />
        </div>
        <div className="campo-grupo">
          <label className="rotulo" htmlFor="exportar-ate">
            Até
          </label>
          <input
            id="exportar-ate"
            type="date"
            className="campo"
            value={ate}
            onChange={(e) => {
              setAte(e.target.value);
              setAtalho('escolher');
            }}
          />
        </div>
        <div className="exportar-botoes">
          <a
            className={'botao' + (invalido ? ' exportar-desabilitado' : '')}
            href={invalido ? undefined : enderecoDoMovimento('pdf', de, ate)}
            aria-disabled={invalido}
            target="_blank"
            rel="noreferrer"
          >
            <FileText size={18} aria-hidden="true" />
            Abrir PDF para imprimir
          </a>
          <a
            className={'botao botao-secundario' + (invalido ? ' exportar-desabilitado' : '')}
            href={invalido ? undefined : enderecoDoMovimento('xlsx', de, ate)}
            aria-disabled={invalido}
            download
          >
            <FileSpreadsheet size={18} aria-hidden="true" />
            Baixar Excel
          </a>
        </div>
      </div>
      {ate < de && <span className="erro-campo">A data final precisa ser igual ou depois da inicial.</span>}
    </section>
  );
}
