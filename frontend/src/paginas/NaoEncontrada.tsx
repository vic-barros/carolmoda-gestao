import { Link } from 'react-router';

import { Cabecalho } from '../componentes/Cabecalho';

export function NaoEncontrada() {
  return (
    <>
      <Cabecalho titulo="Página não encontrada" />
      <p>
        Este endereço não existe. <Link to="/">Voltar ao início</Link>
      </p>
    </>
  );
}
