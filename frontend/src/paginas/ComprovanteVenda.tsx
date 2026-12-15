import { MessageCircle, Printer, Receipt } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';

import { NOME_DA_FORMA } from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import { obterConfiguracao } from '../api/configuracoes';
import { comprovanteDaVenda, obterVenda, type ComprovanteDeVenda, type VendaResumo } from '../api/vendas';
import { Cabecalho } from '../componentes/Cabecalho';
import { DevolucaoDaVenda } from '../componentes/DevolucaoDaVenda';
import { MensagemDeAviso, MensagemDeErro, MensagemDeSucesso } from '../componentes/Mensagens';
import { LinhaDoRecibo, Recibo80mm } from '../componentes/Recibo80mm';
import { data, dataHora, ehHoje, reais } from '../util/formato';
import './ComprovanteVenda.css';

/** Comprovante não fiscal da venda (RF16): imprimir na térmica ou mandar pelo WhatsApp. */
export function ComprovanteVenda() {
  const { id } = useParams();
  const [comprovante, setComprovante] = useState<ComprovanteDeVenda | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [venda, setVenda] = useState<VendaResumo | null>(null);
  const [prazoTroca, setPrazoTroca] = useState<number | null>(null);

  const carregarVenda = useCallback(() => {
    obterVenda(Number(id))
      .then(setVenda)
      .catch(() => {});
  }, [id]);

  useEffect(() => {
    comprovanteDaVenda(Number(id))
      .then(setComprovante)
      .catch((e) => setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar o comprovante.'));
    carregarVenda();
    obterConfiguracao()
      .then((c) => setPrazoTroca(c.prazoTrocaDias))
      .catch(() => {});
  }, [id, carregarVenda]);

  const voltar = { para: '/venda', texto: 'Lançar venda' };
  if (!comprovante) {
    return (
      <>
        <Cabecalho titulo={`Venda nº ${id}`} voltar={voltar} subtitulo={erro ? undefined : 'Carregando…'} />
        {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      </>
    );
  }

  const c = comprovante;
  const recente = ehHoje(c.data) && Date.now() - new Date(c.data).getTime() < 5 * 60 * 1000;
  return (
    <>
      <Cabecalho titulo={`Venda nº ${c.numero}`} subtitulo={`${dataHora(c.data)} · atendida por ${c.atendidaPor}`} voltar={voltar} />
      <div className="comprovante">
        <Recibo80mm loja={c.loja} titulo="COMPROVANTE DE VENDA" cancelado={c.cancelada}>
          <LinhaDoRecibo nome="Venda nº" valor={c.numero} />
          <LinhaDoRecibo nome="Data" valor={dataHora(c.data)} />
          <LinhaDoRecibo nome="Atendida por" valor={c.atendidaPor} />
          {c.cliente && <LinhaDoRecibo nome="Cliente" valor={c.cliente} />}
          <hr />
          {c.descricao && <span>{c.descricao}</span>}
          <LinhaDoRecibo nome="TOTAL" valor={reais(c.total)} forte />
          <hr />
          {c.pagamentos.map((p) => (
            <div key={p.forma}>
              <LinhaDoRecibo
                nome={NOME_DA_FORMA[p.forma].replace(' (a prazo)', '') + (p.parcelasNoCartao && p.parcelasNoCartao > 1 ? ` ${p.parcelasNoCartao}x` : '')}
                valor={reais(p.valor)}
              />
              {p.forma === 'DINHEIRO' && c.dinheiroRecebido !== null && (
                <>
                  <LinhaDoRecibo nome="  Recebido" valor={reais(c.dinheiroRecebido)} />
                  <LinhaDoRecibo nome="  Troco" valor={reais(c.troco ?? 0)} />
                </>
              )}
            </div>
          ))}
          {c.parcelas.length > 0 && (
            <>
              <hr />
              <strong>CREDIÁRIO EM {c.parcelas.length}X</strong>
              {c.parcelas.map((p) => (
                <LinhaDoRecibo key={p.numero} nome={`${p.numero}/${p.totalDeParcelas}  ${data(p.vencimento)}`} valor={reais(p.valor)} />
              ))}
              <span className="recibo-assinatura">{c.cliente}</span>
            </>
          )}
        </Recibo80mm>

        <section className="cartao comprovante-acoes">
          {c.cancelada ? (
            <MensagemDeAviso>Esta venda foi cancelada.</MensagemDeAviso>
          ) : (
            recente && <MensagemDeSucesso>Venda registrada.</MensagemDeSucesso>
          )}
          <button type="button" className="botao botao-secundario" onClick={() => window.print()}>
            <Printer size={18} aria-hidden="true" />
            Imprimir comprovante
          </button>
          {c.linkWhatsApp ? (
            <a className="botao botao-secundario" href={c.linkWhatsApp} target="_blank" rel="noreferrer">
              <MessageCircle size={18} aria-hidden="true" />
              Enviar pelo WhatsApp
            </a>
          ) : (
            <p className="ajuda">Para enviar pelo WhatsApp, a venda precisa ter uma cliente com telefone.</p>
          )}
          <Link to="/venda" className="botao">
            <Receipt size={18} aria-hidden="true" />
            Nova venda
          </Link>
        </section>

        {!c.cancelada && venda && prazoTroca !== null && (
          <DevolucaoDaVenda venda={venda} cliente={c.cliente} prazoTrocaDias={prazoTroca} aoDevolver={carregarVenda} />
        )}
      </div>
    </>
  );
}
