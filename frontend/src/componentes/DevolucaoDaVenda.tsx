import { Banknote, Ticket, Undo2 } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';

import { ErroDaApi } from '../api/cliente';
import type { ClienteResumo } from '../api/clientes';
import { devolverVenda, type DestinoDaDevolucao, type DevolucaoResumo, type VendaResumo } from '../api/vendas';
import { centavos, dataHora, diaLocal, isoDoDia, lerValor, numeroBr, reais } from '../util/formato';
import { BuscaDeCliente } from './BuscaDeCliente';
import { CampoDinheiro } from './CampoDinheiro';
import { ErroDoCampo, MensagemDeErro, MensagemDeSucesso } from './Mensagens';
import './DevolucaoDaVenda.css';

interface Props {
  venda: VendaResumo;
  /** Nome da cliente da venda, se houver. */
  cliente: string | null;
  prazoTrocaDias: number;
  aoDevolver: () => void;
}

/** Dias corridos entre o dia da compra e hoje (pelo calendário, não por horas). */
function diasDesde(registradaEm: string): number {
  const compra = diaLocal(registradaEm.slice(0, 10));
  const hoje = diaLocal(isoDoDia(new Date()));
  return Math.round((hoje.getTime() - compra.getTime()) / 86_400_000);
}

/**
 * Devolução da venda (RF15): toda ou parte, em dinheiro (sai da gaveta) ou em crédito no cadastro da cliente.
 * Quem está no caixa escolhe; o sistema só impede o que não fecha a conta (prazo, valor, gaveta).
 */
export function DevolucaoDaVenda({ venda, cliente, prazoTrocaDias, aoDevolver }: Props) {
  const [aberta, setAberta] = useState(false);
  const [valor, setValor] = useState('');
  const [motivo, setMotivo] = useState('');
  const [destino, setDestino] = useState<DestinoDaDevolucao>('CREDITO');
  const [clienteDoCredito, setClienteDoCredito] = useState<ClienteResumo | null>(null);
  const [erros, setErros] = useState<Record<string, string>>({});
  const [erro, setErro] = useState<string | null>(null);
  const [salvando, setSalvando] = useState(false);
  const [feita, setFeita] = useState<{ devolucao: DevolucaoResumo; nome: string | null } | null>(null);

  const resta = (centavos(venda.valorTotal) - centavos(venda.devolvido)) / 100;
  const dias = diasDesde(venda.registradaEm);
  const noPrazo = dias <= prazoTrocaDias;
  const soCredito = venda.crediario !== null;
  const precisaEscolherCliente = destino === 'CREDITO' && venda.clienteId === null;

  function abrir() {
    setValor(numeroBr(resta));
    setMotivo('');
    setDestino(soCredito ? 'CREDITO' : venda.clienteId === null ? 'DINHEIRO' : 'CREDITO');
    setClienteDoCredito(null);
    setErros({});
    setErro(null);
    setFeita(null);
    setAberta(true);
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    const numero = lerValor(valor);
    const novos: Record<string, string> = {};
    if (numero === null || numero <= 0) novos.valor = 'Informe o valor devolvido.';
    else if (centavos(numero) > centavos(resta)) novos.valor = `Desta venda dá para devolver até ${reais(resta)}.`;
    if (!motivo.trim()) novos.motivo = 'Informe o motivo da devolução.';
    if (precisaEscolherCliente && !clienteDoCredito) novos.cliente = 'Escolha a cliente que vai ficar com o crédito.';
    setErros(novos);
    if (Object.keys(novos).length > 0 || numero === null) return;

    setSalvando(true);
    setErro(null);
    try {
      const devolucao = await devolverVenda(venda.id, {
        valor: numero,
        motivo: motivo.trim(),
        destino,
        clienteId: precisaEscolherCliente ? clienteDoCredito?.id : undefined,
      });
      setFeita({ devolucao, nome: venda.clienteId === null ? (clienteDoCredito?.nome ?? null) : cliente });
      setAberta(false);
      aoDevolver();
    } catch (falha) {
      setErro(falha instanceof ErroDaApi ? falha.message : 'Não foi possível registrar a devolução.');
    } finally {
      setSalvando(false);
    }
  }

  const sucesso = feita && (
    <MensagemDeSucesso>
      {feita.devolucao.destino === 'DINHEIRO' ? (
        <>Devolução registrada. Entregue {reais(feita.devolucao.valor)} da gaveta para a cliente.</>
      ) : (
        <>
          {reais(feita.devolucao.valor)} {feita.nome ? `ficaram de crédito para ${feita.nome}` : 'ficaram de crédito'}
          {feita.devolucao.saldoDeCredito !== null && <> (saldo agora: {reais(feita.devolucao.saldoDeCredito)})</>}.{' '}
          {feita.devolucao.clienteId && <Link to={`/clientes/${feita.devolucao.clienteId}`}>Ver ficha</Link>}
        </>
      )}
    </MensagemDeSucesso>
  );

  return (
    <section className="cartao devolucao" aria-labelledby="devolucao-titulo">
      <h2 id="devolucao-titulo">Troca e devolução</h2>

      {venda.devolucoes.length > 0 && (
        <ul className="devolucao-lista">
          {venda.devolucoes.map((d) => (
            <li key={d.id}>
              <span className="devolucao-lista-icone" aria-hidden="true">
                {d.destino === 'DINHEIRO' ? <Banknote size={16} /> : <Ticket size={16} />}
              </span>
              <span>
                <span>
                  <strong>{reais(d.valor)}</strong> {d.destino === 'DINHEIRO' ? 'devolvidos em dinheiro' : 'em crédito para a cliente'}
                </span>
                <span className="ajuda">
                  {dataHora(d.registradaEm)} · {d.motivo}
                </span>
              </span>
            </li>
          ))}
        </ul>
      )}

      {sucesso}

      {resta <= 0 ? (
        <p className="ajuda">O valor todo desta venda já foi devolvido.</p>
      ) : !noPrazo ? (
        <p className="ajuda">
          Passou o prazo de troca ({prazoTrocaDias === 0 ? 'só no dia da compra' : `${prazoTrocaDias} ${prazoTrocaDias === 1 ? 'dia' : 'dias'}`}). O prazo
          pode ser mudado em Configurações.
        </p>
      ) : !aberta ? (
        <>
          <p className="ajuda">
            {venda.devolvido > 0 ? `Ainda dá para devolver ${reais(resta)}. ` : ''}
            {prazoTrocaDias - dias === 0 ? 'Hoje é o último dia para troca.' : `Faltam ${prazoTrocaDias - dias} ${prazoTrocaDias - dias === 1 ? 'dia' : 'dias'} para acabar o prazo de troca.`}
          </p>
          <button type="button" className="botao botao-secundario" onClick={abrir}>
            <Undo2 size={18} aria-hidden="true" />
            Devolver
          </button>
        </>
      ) : (
        <form className="devolucao-form" onSubmit={enviar} noValidate>
          <div className="campo-grupo">
            <label className="rotulo" htmlFor="dev-valor">
              Valor devolvido
            </label>
            <CampoDinheiro id="dev-valor" valor={valor} aoMudar={setValor} erro={erros.valor} autoFocus />
            <ErroDoCampo id="dev-valor" erro={erros.valor} />
            {venda.devolvido === 0 && <span className="ajuda">Se a cliente devolveu só uma peça, troque pelo valor dela.</span>}
          </div>

          <div className="campo-grupo">
            <label className="rotulo" htmlFor="dev-motivo">
              Motivo
            </label>
            <input
              id="dev-motivo"
              className="campo"
              maxLength={200}
              placeholder="Ex.: não serviu, trocou por outro tamanho"
              value={motivo}
              onChange={(e) => setMotivo(e.target.value)}
              aria-invalid={erros.motivo ? true : undefined}
              aria-describedby={erros.motivo ? 'dev-motivo-erro' : undefined}
            />
            <ErroDoCampo id="dev-motivo" erro={erros.motivo} />
          </div>

          <div className="campo-grupo">
            <span className="rotulo" id="dev-destino-rotulo">
              Como devolver
            </span>
            <div className="segmentado devolucao-destino" role="group" aria-labelledby="dev-destino-rotulo">
              <button type="button" aria-pressed={destino === 'DINHEIRO'} disabled={soCredito} onClick={() => setDestino('DINHEIRO')}>
                <Banknote size={16} aria-hidden="true" />
                Dinheiro
              </button>
              <button type="button" aria-pressed={destino === 'CREDITO'} onClick={() => setDestino('CREDITO')}>
                <Ticket size={16} aria-hidden="true" />
                Crédito na loja
              </button>
            </div>
            <span className="ajuda">
              {soCredito
                ? 'Esta venda teve parte no crediário, então a devolução vira crédito. Ele pode abater as parcelas.'
                : destino === 'DINHEIRO'
                  ? 'O valor sai da gaveta do caixa aberto.'
                  : venda.clienteId !== null
                    ? `Fica de crédito no cadastro de ${cliente ?? 'cliente'}, para usar em compras ou em parcelas.`
                    : 'Fica de crédito no cadastro da cliente, para usar em compras ou em parcelas.'}
            </span>
          </div>

          {precisaEscolherCliente && (
            <div className="campo-grupo">
              <label className="rotulo" htmlFor="dev-cliente">
                Cliente que fica com o crédito
              </label>
              {clienteDoCredito ? (
                <div className="devolucao-cliente">
                  <strong>{clienteDoCredito.nome}</strong>
                  <button type="button" className="botao botao-secundario botao-pequeno" onClick={() => setClienteDoCredito(null)}>
                    Trocar
                  </button>
                </div>
              ) : (
                <BuscaDeCliente id="dev-cliente" aoEscolher={setClienteDoCredito} />
              )}
              <ErroDoCampo id="dev-cliente" erro={erros.cliente} />
              <span className="ajuda">A venda foi sem cliente. Se ela não tiver cadastro, cadastre em Clientes antes.</span>
            </div>
          )}

          {erro && <MensagemDeErro>{erro}</MensagemDeErro>}

          <div className="devolucao-botoes">
            <button type="button" className="botao botao-secundario" onClick={() => setAberta(false)} disabled={salvando}>
              Cancelar
            </button>
            <button type="submit" className="botao" disabled={salvando}>
              {salvando ? 'Registrando…' : 'Registrar devolução'}
            </button>
          </div>
        </form>
      )}
    </section>
  );
}
