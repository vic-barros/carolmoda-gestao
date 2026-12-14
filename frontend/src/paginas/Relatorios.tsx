import { Cabecalho } from '../componentes/Cabecalho';
import { ExportarMovimento } from '../componentes/ExportarMovimento';

/** Relatórios (RF31–RF33). Por enquanto, a exportação do movimento; os gráficos entram no PR da tela. */
export function Relatorios() {
  return (
    <>
      <Cabecalho titulo="Relatórios" subtitulo="Movimento do caixa em PDF ou Excel, por dia ou por período" />
      <ExportarMovimento />
    </>
  );
}
