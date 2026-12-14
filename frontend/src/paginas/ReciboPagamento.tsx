import { MessageCircle, Printer, UserRound } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';

import { NOME_DA_FORMA } from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import { reciboDoPagamento, type ReciboDePagamento } from '../api/crediario';
import { Cabecalho } from '../componentes/Cabecalho';
import { MensagemDeAviso, MensagemDeErro, MensagemDeSucesso } from '../componentes/Mensagens';
import { LinhaDoRecibo, Recibo80mm } from '../componentes/Recibo80mm';
import { data, dataHora, ehHoje, reais } from '../util/formato';
import './ComprovanteVenda.css';

/** Recibo do pagamento de crediário (RF23): imprimir na térmica ou mandar pelo WhatsApp. */
export function ReciboPagamento() {
  const { id } = useParams();
  const [recibo, setRecibo] = useState<ReciboDePagamento | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    reciboDoPagamento(Number(id))
      .then(setRecibo)
      .catch((e) => setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar o recibo.'));
  }, [id]);

  if (!recibo) {
    return (
      <>
        <Cabecalho titulo={`Recibo nº ${id}`} voltar={{ para: '/clientes', texto: 'Clientes' }} subtitulo={erro ? undefined : 'Carregando…'} />
        {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      </>
    );
  }

  const r = recibo;
  const recente = ehHoje(r.data) && Date.now() - new Date(r.data).getTime() < 5 * 60 * 1000;
  return (
    <>
      <Cabecalho
        titulo={`Recibo nº ${r.numero}`}
        subtitulo={`${r.cliente} · ${dataHora(r.data)} · recebido por ${r.recebidoPor}`}
        voltar={{ para: `/clientes/${r.clienteId}`, texto: 'Ficha da cliente' }}
      />
      <div className="comprovante">
        <Recibo80mm loja={r.loja} titulo={r.estornado ? 'RECIBO DE PAGAMENTO · ESTORNADO' : 'RECIBO DE PAGAMENTO'}>
          <LinhaDoRecibo nome="Recibo nº" valor={r.numero} />
          <LinhaDoRecibo nome="Data" valor={dataHora(r.data)} />
          <LinhaDoRecibo nome="Recebido por" valor={r.recebidoPor} />
          <LinhaDoRecibo nome="Cliente" valor={r.cliente} />
          <hr />
          <LinhaDoRecibo nome="VALOR PAGO" valor={reais(r.valor)} forte />
          <LinhaDoRecibo nome="Forma" valor={NOME_DA_FORMA[r.forma]} />
          {r.dinheiroRecebido !== null && (
            <>
              <LinhaDoRecibo nome="Recebido" valor={reais(r.dinheiroRecebido)} />
              <LinhaDoRecibo nome="Troco" valor={reais(r.troco ?? 0)} />
            </>
          )}
          <hr />
          <strong>ABATEU</strong>
          {r.abatimentos.map((a, i) => (
            <LinhaDoRecibo
              key={i}
              nome={`${a.numero}/${a.totalDeParcelas} de ${data(a.dataDaCompra).substring(0, 5)}  venc. ${data(a.vencimento).substring(0, 5)}`}
              valor={reais(a.valor)}
            />
          ))}
          <hr />
          <LinhaDoRecibo nome="FICA DEVENDO" valor={reais(r.saldoDevedor)} forte />
          {r.proximoVencimento && <LinhaDoRecibo nome="Próximo vencimento" valor={data(r.proximoVencimento)} />}
        </Recibo80mm>

        <section className="cartao comprovante-acoes">
          {r.estornado ? (
            <MensagemDeAviso>Este pagamento foi estornado.</MensagemDeAviso>
          ) : (
            recente && <MensagemDeSucesso>Pagamento registrado.</MensagemDeSucesso>
          )}
          <button type="button" className="botao botao-secundario" onClick={() => window.print()}>
            <Printer size={18} aria-hidden="true" />
            Imprimir recibo
          </button>
          {r.linkWhatsApp && (
            <a className="botao botao-secundario" href={r.linkWhatsApp} target="_blank" rel="noreferrer">
              <MessageCircle size={18} aria-hidden="true" />
              Enviar pelo WhatsApp
            </a>
          )}
          <Link to={`/clientes/${r.clienteId}`} className="botao">
            <UserRound size={18} aria-hidden="true" />
            Voltar à ficha
          </Link>
        </section>
      </div>
    </>
  );
}
