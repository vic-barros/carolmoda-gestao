import { Hammer } from 'lucide-react';

import { Cabecalho } from '../componentes/Cabecalho';

/** Lugar de cada tela enquanto ela não é feita: os próximos PRs trocam pela tela de verdade. */
export function EmConstrucao({ titulo }: { titulo: string }) {
  return (
    <>
      <Cabecalho titulo={titulo} />
      <section className="cartao" style={{ padding: 32, display: 'flex', alignItems: 'center', gap: 12 }}>
        <Hammer size={20} aria-hidden="true" />
        <span>Esta tela ainda vai ser feita.</span>
      </section>
    </>
  );
}
