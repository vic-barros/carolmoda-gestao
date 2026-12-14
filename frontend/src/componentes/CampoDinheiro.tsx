import { lerValor, numeroBr } from '../util/formato';

interface Props {
  id: string;
  valor: string;
  aoMudar: (texto: string) => void;
  rotuloAcessivel?: string;
  erro?: string;
  grande?: boolean;
  autoFocus?: boolean;
  campoRef?: React.Ref<HTMLInputElement>;
}

/** Campo de valor em reais: aceita vírgula ou ponto e, ao sair do campo, arruma para "1.234,50". */
export function CampoDinheiro({ id, valor, aoMudar, rotuloAcessivel, erro, grande, autoFocus, campoRef }: Props) {
  function arrumar() {
    const numero = lerValor(valor);
    if (numero !== null) aoMudar(numeroBr(numero));
  }
  return (
    <div className={'campo-dinheiro' + (grande ? ' campo-dinheiro-grande' : '')}>
      <span aria-hidden="true">R$</span>
      <input
        id={id}
        ref={campoRef}
        className="campo"
        inputMode="decimal"
        autoComplete="off"
        autoFocus={autoFocus}
        aria-label={rotuloAcessivel}
        aria-invalid={erro ? true : undefined}
        aria-describedby={erro ? id + '-erro' : undefined}
        value={valor}
        onChange={(e) => aoMudar(e.target.value)}
        onBlur={arrumar}
      />
    </div>
  );
}
