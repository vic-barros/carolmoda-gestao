import { isoDoDia } from '../util/formato';
import './SeletorDePeriodo.css';

export type Atalho = 'hoje' | 'ontem' | 'semana' | 'mes' | 'mesPassado' | 'escolher';

const ATALHOS: { id: Atalho; nome: string }[] = [
  { id: 'hoje', nome: 'Hoje' },
  { id: 'ontem', nome: 'Ontem' },
  { id: 'semana', nome: 'Últimos 7 dias' },
  { id: 'mes', nome: 'Este mês' },
  { id: 'mesPassado', nome: 'Mês passado' },
  { id: 'escolher', nome: 'Escolher datas' },
];

/** De e até de cada atalho, em datas locais ("2026-12-14"). */
export function periodoDoAtalho(atalho: Atalho): [string, string] {
  const hoje = new Date();
  const dias = (n: number) => new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate() - n);
  switch (atalho) {
    case 'ontem':
      return [isoDoDia(dias(1)), isoDoDia(dias(1))];
    case 'semana':
      return [isoDoDia(dias(6)), isoDoDia(hoje)];
    case 'mes':
      return [isoDoDia(new Date(hoje.getFullYear(), hoje.getMonth(), 1)), isoDoDia(hoje)];
    case 'mesPassado':
      return [isoDoDia(new Date(hoje.getFullYear(), hoje.getMonth() - 1, 1)), isoDoDia(new Date(hoje.getFullYear(), hoje.getMonth(), 0))];
    default:
      return [isoDoDia(hoje), isoDoDia(hoje)];
  }
}

export interface Periodo {
  atalho: Atalho;
  de: string;
  ate: string;
}

export const periodoValido = (p: Periodo) => !!p.de && !!p.ate && p.ate >= p.de;

/** Atalhos de período e as datas De/Até. Escolher uma data à mão marca "Escolher datas". */
export function SeletorDePeriodo({ periodo, aoMudar, prefixo }: { periodo: Periodo; aoMudar: (p: Periodo) => void; prefixo: string }) {
  return (
    <div className="periodo">
      <div className="segmentado periodo-atalhos" role="group" aria-label="Período">
        {ATALHOS.map((a) => (
          <button
            key={a.id}
            type="button"
            aria-pressed={periodo.atalho === a.id}
            onClick={() => {
              if (a.id === 'escolher') return aoMudar({ ...periodo, atalho: 'escolher' });
              const [de, ate] = periodoDoAtalho(a.id);
              aoMudar({ atalho: a.id, de, ate });
            }}
          >
            {a.nome}
          </button>
        ))}
      </div>
      <div className="periodo-datas">
        <div className="campo-grupo">
          <label className="rotulo" htmlFor={prefixo + '-de'}>
            De
          </label>
          <input id={prefixo + '-de'} type="date" className="campo" value={periodo.de} onChange={(e) => aoMudar({ atalho: 'escolher', de: e.target.value, ate: periodo.ate })} />
        </div>
        <div className="campo-grupo">
          <label className="rotulo" htmlFor={prefixo + '-ate'}>
            Até
          </label>
          <input id={prefixo + '-ate'} type="date" className="campo" value={periodo.ate} onChange={(e) => aoMudar({ atalho: 'escolher', de: periodo.de, ate: e.target.value })} />
        </div>
      </div>
      {periodo.ate < periodo.de && <span className="erro-campo">A data final precisa ser igual ou depois da inicial.</span>}
    </div>
  );
}
