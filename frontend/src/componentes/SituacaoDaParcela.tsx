import type { ParcelaResumo } from '../api/crediario';

/** Etiqueta da situação da parcela: Paga, Vencida há N dias, Vence hoje, A vencer, Cancelada. */
export function SituacaoDaParcela({ parcela }: { parcela: ParcelaResumo }) {
  const emParte = parcela.pago > 0 && parcela.saldo > 0 ? ' · pago em parte' : '';
  switch (parcela.situacao) {
    case 'PAGA':
      return <span className="chip chip-verde">Paga</span>;
    case 'VENCIDA':
      return (
        <span className="chip chip-vermelho">
          Vencida há {parcela.diasDeAtraso} {parcela.diasDeAtraso === 1 ? 'dia' : 'dias'}
          {emParte}
        </span>
      );
    case 'VENCE_HOJE':
      return <span className="chip chip-amarelo">Vence hoje{emParte}</span>;
    case 'CANCELADA':
      return <span className="chip chip-cinza">Cancelada</span>;
    default:
      return <span className="chip chip-cinza">A vencer{emParte}</span>;
  }
}
