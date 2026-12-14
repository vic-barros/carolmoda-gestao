import { Bell, ChevronLeft } from 'lucide-react';
import { useEffect, useState, type ReactNode } from 'react';
import { Link } from 'react-router';

import { buscarContador, type ContadorDeAvisos } from '../api/notificacoes';

const ATUALIZAR_A_CADA_MS = 5 * 60 * 1000;

interface Props {
  titulo: string;
  subtitulo?: ReactNode;
  /** Botões à direita, antes do sino. */
  acoes?: ReactNode;
  /** Link "voltar" acima do título. */
  voltar?: { para: string; texto: string };
}

/** Título da tela, ações e o sino com o contador do crediário (RF40), atualizado a cada 5 minutos. */
export function Cabecalho({ titulo, subtitulo, acoes, voltar }: Props) {
  const [contador, setContador] = useState<ContadorDeAvisos | null>(null);

  useEffect(() => {
    const atualizar = () => buscarContador().then(setContador).catch(() => setContador(null));
    atualizar();
    const intervalo = setInterval(atualizar, ATUALIZAR_A_CADA_MS);
    return () => clearInterval(intervalo);
  }, []);

  const total = contador?.total ?? 0;
  return (
    <header className="cabecalho">
      <div>
        {voltar && (
          <Link to={voltar.para} className="voltar">
            <ChevronLeft size={16} aria-hidden="true" />
            {voltar.texto}
          </Link>
        )}
        <h1>{titulo}</h1>
        {subtitulo && <p>{subtitulo}</p>}
      </div>
      <div className="cabecalho-acoes">
        {acoes}
        <Link to="/crediario" className="sino" aria-label={`Avisos do crediário: ${total}`}>
          <Bell size={20} strokeWidth={1.75} aria-hidden="true" />
          {total > 0 && <span>{total}</span>}
        </Link>
      </div>
    </header>
  );
}
