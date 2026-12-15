import { CircleCheck, Lock, TriangleAlert } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router';

import {
  caixaAtual,
  fecharCaixa,
  NOME_DO_DESTINO,
  type DestinoDoDinheiro,
  type Fechamento,
  type SessaoDeCaixa,
} from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import { Cabecalho } from '../componentes/Cabecalho';
import { CampoDinheiro } from '../componentes/CampoDinheiro';
import { MensagemDeErro } from '../componentes/Mensagens';
import { centavos, lerValor, numeroBr, reais } from '../util/formato';
import { ICONE_DO_DESTINO } from './Caixa';
import './FecharCaixa.css';

const ONDE_CONFERIR: Record<DestinoDoDinheiro, string> = {
  GAVETA: 'Dinheiro contado, com o troco de amanhã',
  MAQUINETA: 'Total do relatório da maquineta',
  CONTA_CNPJ: 'Pix recebidos no extrato do banco',
};

const CAMPO_DO_DESTINO: Record<DestinoDoDinheiro, 'dinheiroNaGaveta' | 'maquineta' | 'contaCnpj'> = {
  GAVETA: 'dinheiroNaGaveta',
  MAQUINETA: 'maquineta',
  CONTA_CNPJ: 'contaCnpj',
};

/**
 * Fechamento do caixa (RF29). Por padrão fecha com os valores que o sistema calculou; quem quiser confere
 * gaveta, maquineta e conta do CNPJ. O que ficar em branco na conferência fecha sem conferência.
 */
export function FecharCaixa() {
  const navegar = useNavigate();
  const [sessao, setSessao] = useState<SessaoDeCaixa | null | undefined>(undefined);
  const [conferir, setConferir] = useState(false);
  const [conferido, setConferido] = useState<Record<DestinoDoDinheiro, string>>({ GAVETA: '', MAQUINETA: '', CONTA_CNPJ: '' });
  const [observacao, setObservacao] = useState('');
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  useEffect(() => {
    caixaAtual()
      .then(setSessao)
      .catch((e) => setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar o caixa.'));
  }, []);

  if (sessao === null) {
    return <Navigate to="/caixa" replace />;
  }
  const voltar = { para: '/caixa', texto: 'Caixa' };
  if (sessao === undefined) {
    return (
      <>
        <Cabecalho titulo="Fechar caixa" voltar={voltar} subtitulo={erro ? undefined : 'Carregando…'} />
        {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      </>
    );
  }

  const valores = Object.fromEntries(
    sessao.destinos.map((d) => [d.destino, conferir ? lerValor(conferido[d.destino]) : null]),
  ) as Record<DestinoDoDinheiro, number | null>;
  const algumNaoBate = sessao.destinos.some(
    (d) => valores[d.destino] !== null && centavos(valores[d.destino]!) !== centavos(d.esperado),
  );
  const faltaObservacao = algumNaoBate && !observacao.trim();

  function mudarModo(querConferir: boolean) {
    setConferir(querConferir);
    setErro(null);
  }

  async function fechar(evento: FormEvent) {
    evento.preventDefault();
    if (faltaObservacao) {
      setErro('O conferido não bate com o esperado. Explique a diferença na observação.');
      return;
    }
    setErro(null);
    setEnviando(true);
    const fechamento: Fechamento = { observacao: observacao.trim() };
    for (const d of sessao!.destinos) {
      const valor = valores[d.destino];
      if (valor !== null) fechamento[CAMPO_DO_DESTINO[d.destino]] = valor;
    }
    try {
      const fechado = await fecharCaixa(fechamento);
      navegar('/caixa', { replace: true, state: { fechado } });
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível fechar o caixa.');
      setEnviando(false);
    }
  }

  return (
    <form className="fechar" onSubmit={fechar} noValidate>
      <Cabecalho titulo="Fechar caixa" subtitulo="Confira o resumo do dia e feche o caixa" voltar={voltar} />

      <section className="cartao fechar-modo">
        <div className="segmentado" role="group" aria-label="Como fechar">
          <button type="button" id="modo-direto" aria-pressed={!conferir} onClick={() => mudarModo(false)}>
            Fechar com os valores do sistema
          </button>
          <button type="button" id="modo-conferir" aria-pressed={conferir} onClick={() => mudarModo(true)}>
            Conferir os valores
          </button>
        </div>
        <p className="ajuda">
          {conferir
            ? 'Conte a gaveta e compare com a maquineta e o extrato. Se bater, é só clicar em "Bateu". O que ficar em branco fecha sem conferência.'
            : 'O sistema já somou tudo o que entrou e saiu. Se quiser contar a gaveta ou comparar com a maquineta e o extrato, escolha "Conferir os valores".'}
        </p>
      </section>

      <div className="fechar-destinos">
        {sessao.destinos.map((d) => {
          const Icone = ICONE_DO_DESTINO[d.destino];
          const informado = valores[d.destino];
          const diferenca = informado === null ? null : (centavos(informado) - centavos(d.esperado)) / 100;
          const id = 'conferido-' + d.destino.toLowerCase();
          return (
            <section key={d.destino} className="cartao fechar-destino">
              <div className="fechar-destino-titulo">
                <span className="icone-quadrado">
                  <Icone size={20} aria-hidden="true" />
                </span>
                <div>
                  <h2>{NOME_DO_DESTINO[d.destino]}</h2>
                  <span className="ajuda">{conferir ? ONDE_CONFERIR[d.destino] : 'Calculado pelo sistema'}</span>
                </div>
              </div>
              {conferir ? (
                <>
                  <div className="fechar-linha">
                    <span>Esperado pelo sistema</span>
                    <strong>{reais(d.esperado)}</strong>
                  </div>
                  <div className="campo-grupo">
                    <label className="rotulo" htmlFor={id}>
                      Conferido
                    </label>
                    <div className="fechar-conferido">
                      <CampoDinheiro
                        id={id}
                        valor={conferido[d.destino]}
                        aoMudar={(texto) => setConferido({ ...conferido, [d.destino]: texto })}
                        grande
                      />
                      <button
                        type="button"
                        id={'bateu-' + d.destino.toLowerCase()}
                        className="botao botao-secundario"
                        onClick={() => setConferido({ ...conferido, [d.destino]: numeroBr(d.esperado) })}
                      >
                        <CircleCheck size={18} aria-hidden="true" />
                        Bateu
                      </button>
                    </div>
                  </div>
                  <Diferenca valor={diferenca} />
                </>
              ) : (
                <strong className="fechar-valor">{reais(d.esperado)}</strong>
              )}
            </section>
          );
        })}
      </div>

      <div className="fechar-rodape">
        <section className="cartao fechar-observacao">
          <label className="rotulo" htmlFor="observacao">
            Observação{' '}
            {algumNaoBate ? (
              <span className="fechar-obrigatoria">· obrigatória porque algum valor não bateu</span>
            ) : (
              <span className="fechar-opcional">(opcional)</span>
            )}
          </label>
          <textarea
            id="observacao"
            className="campo"
            rows={3}
            maxLength={500}
            placeholder="Ex.: troco dado a mais na venda das 15h"
            aria-invalid={faltaObservacao && erro ? true : undefined}
            value={observacao}
            onChange={(e) => setObservacao(e.target.value)}
          />
        </section>
        <section className="cartao fechar-resumo">
          <h2>Resumo do caixa</h2>
          <Linha nome="Vendas" valor={reais(sessao.totalVendas)} />
          <Linha nome="No crediário (a prazo)" valor={reais(sessao.totalVendasNoCrediario)} />
          <Linha nome="Recebido do crediário" valor={reais(sessao.totalRecebidoCrediario)} />
          <Linha nome="Sangrias" valor={'− ' + reais(sessao.totalSangrias)} />
          <Linha nome="Suprimentos" valor={reais(sessao.totalSuprimentos)} />
          {sessao.totalDevolvidoEmDinheiro > 0 && <Linha nome="Devoluções em dinheiro" valor={'− ' + reais(sessao.totalDevolvidoEmDinheiro)} />}
          <p className="ajuda">Depois de fechado, nada mais entra neste caixa. Correções vão para o caixa do dia seguinte.</p>
          {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
          <button type="submit" id="fechar-caixa" className="botao" disabled={enviando}>
            <Lock size={18} aria-hidden="true" />
            {enviando ? 'Fechando…' : 'Fechar caixa'}
          </button>
        </section>
      </div>
    </form>
  );
}

function Diferenca({ valor }: { valor: number | null }) {
  if (valor === null) {
    return (
      <div className="fechar-diferenca fechar-diferenca-vazia">
        <span>Diferença</span>
        <span>Não conferido</span>
      </div>
    );
  }
  if (valor === 0) {
    return (
      <div className="fechar-diferenca fechar-diferenca-ok">
        <span>Diferença</span>
        <span>
          <CircleCheck size={16} aria-hidden="true" />
          Bate
        </span>
      </div>
    );
  }
  return (
    <div className="fechar-diferenca fechar-diferenca-erro">
      <span>Diferença</span>
      <span>
        <TriangleAlert size={16} aria-hidden="true" />
        {valor < 0 ? `Faltam ${reais(-valor)}` : `Sobram ${reais(valor)}`}
      </span>
    </div>
  );
}

function Linha({ nome, valor }: { nome: string; valor: string }) {
  return (
    <div className="fechar-linha">
      <span>{nome}</span>
      <span>{valor}</span>
    </div>
  );
}
