import {
  ArrowDownToLine,
  ArrowUpFromLine,
  Banknote,
  CreditCard,
  Landmark,
  Lock,
  LockOpen,
  type LucideIcon,
} from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useLocation } from 'react-router';

import {
  abrirCaixa,
  caixaAtual,
  NOME_DA_FORMA,
  NOME_DO_DESTINO,
  registrarMovimento,
  type DestinoDoDinheiro,
  type SessaoDeCaixa,
  type TipoDeMovimento,
} from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import { useNomesDasUsuarias } from '../api/usuarios';
import { Cabecalho } from '../componentes/Cabecalho';
import { CampoDinheiro } from '../componentes/CampoDinheiro';
import { ErroDoCampo, MensagemDeAviso, MensagemDeErro, MensagemDeSucesso } from '../componentes/Mensagens';
import { dataCurta, ehHoje, hora, lerValor, reais, reaisComSinal } from '../util/formato';
import './Caixa.css';

export const ICONE_DO_DESTINO: Record<DestinoDoDinheiro, LucideIcon> = {
  GAVETA: Banknote,
  MAQUINETA: CreditCard,
  CONTA_CNPJ: Landmark,
};

const AJUDA_DO_DESTINO: Record<DestinoDoDinheiro, string> = {
  GAVETA: 'Troco + dinheiro − sangrias + suprimentos',
  MAQUINETA: 'Débito, crédito e Pix na maquineta',
  CONTA_CNPJ: 'Pix direto na conta',
};

/** Tela do caixa (RF26–RF28): abre o caixa, mostra o dia e registra sangrias e suprimentos. */
export function Caixa() {
  const [sessao, setSessao] = useState<SessaoDeCaixa | null | undefined>(undefined);
  const [erroAoCarregar, setErroAoCarregar] = useState<string | null>(null);
  const local = useLocation();
  const fechado = (local.state as { fechado?: SessaoDeCaixa } | null)?.fechado;

  useEffect(() => {
    caixaAtual()
      .then(setSessao)
      .catch((e) => setErroAoCarregar(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar o caixa.'));
  }, []);

  if (erroAoCarregar) {
    return (
      <>
        <Cabecalho titulo="Caixa" />
        <MensagemDeErro>{erroAoCarregar}</MensagemDeErro>
      </>
    );
  }
  if (sessao === undefined) {
    return <Cabecalho titulo="Caixa" subtitulo="Carregando…" />;
  }
  if (sessao === null) {
    return <CaixaFechado fechado={fechado} aoAbrir={setSessao} />;
  }
  return <CaixaAberto sessao={sessao} aoAtualizar={setSessao} />;
}

function CaixaFechado({ fechado, aoAbrir }: { fechado?: SessaoDeCaixa; aoAbrir: (s: SessaoDeCaixa) => void }) {
  const [troco, setTroco] = useState('');
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  async function abrir(evento: FormEvent) {
    evento.preventDefault();
    const valor = lerValor(troco);
    if (valor === null) {
      setErro('Informe o troco inicial (pode ser zero).');
      return;
    }
    setErro(null);
    setEnviando(true);
    try {
      aoAbrir(await abrirCaixa(valor));
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível abrir o caixa.');
    } finally {
      setEnviando(false);
    }
  }

  const comDiferenca = fechado?.destinos.filter((d) => d.diferenca !== null && d.diferenca !== 0) ?? [];
  return (
    <>
      <Cabecalho titulo="Caixa" subtitulo="O caixa está fechado" />
      {fechado && (
        <MensagemDeSucesso>
          Caixa fechado às {hora(fechado.fechadaEm!)}
          {fechado.destinos.every((d) => d.conferido === null) ? ' com os valores do sistema' : ''}. O backup do dia foi
          iniciado.
          {comDiferenca.length > 0 &&
            ' Diferenças: ' +
              comDiferenca.map((d) => `${NOME_DO_DESTINO[d.destino]} ${reaisComSinal(d.diferenca!)}`).join(', ') +
              '.'}
        </MensagemDeSucesso>
      )}
      <form className="cartao caixa-abrir" onSubmit={abrir}>
        <span className="icone-quadrado">
          <LockOpen size={20} aria-hidden="true" />
        </span>
        <div className="caixa-abrir-texto">
          <h2>Abrir o caixa</h2>
          <p className="ajuda">Conte o dinheiro que está na gaveta para começar o dia. Sem caixa aberto, não dá para lançar vendas nem receber pagamentos.</p>
        </div>
        <div className="campo-grupo caixa-abrir-campo">
          <label className="rotulo" htmlFor="troco">
            Troco inicial
          </label>
          <CampoDinheiro id="troco" valor={troco} aoMudar={setTroco} erro={erro ?? undefined} autoFocus />
        </div>
        <button type="submit" className="botao" disabled={enviando}>
          <LockOpen size={18} aria-hidden="true" />
          {enviando ? 'Abrindo…' : 'Abrir caixa'}
        </button>
        {erro && (
          <div className="caixa-abrir-erro">
            <ErroDoCampo id="troco" erro={erro} />
          </div>
        )}
      </form>
    </>
  );
}

function CaixaAberto({ sessao, aoAtualizar }: { sessao: SessaoDeCaixa; aoAtualizar: (s: SessaoDeCaixa) => void }) {
  const nomeDa = useNomesDasUsuarias();
  const [tipo, setTipo] = useState<TipoDeMovimento>('SANGRIA');
  const campoValor = useRef<HTMLInputElement>(null);

  function novoMovimento(t: TipoDeMovimento) {
    setTipo(t);
    campoValor.current?.focus();
  }

  const aberto = ehHoje(sessao.abertaEm)
    ? `Aberto hoje às ${hora(sessao.abertaEm)}`
    : `Aberto em ${dataCurta(sessao.abertaEm)} às ${hora(sessao.abertaEm)}`;
  const quem = nomeDa(sessao.abertaPor);
  const saldoMovimentos = sessao.totalSuprimentos - sessao.totalSangrias;

  return (
    <>
      <Cabecalho
        titulo="Caixa"
        subtitulo={`${aberto}${quem ? ' por ' + quem : ''} · troco inicial ${reais(sessao.trocoInicial)}`}
        acoes={
          <>
            <button type="button" className="botao botao-secundario" onClick={() => novoMovimento('SANGRIA')}>
              <ArrowDownToLine size={18} aria-hidden="true" />
              Sangria
            </button>
            <button type="button" className="botao botao-secundario" onClick={() => novoMovimento('SUPRIMENTO')}>
              <ArrowUpFromLine size={18} aria-hidden="true" />
              Suprimento
            </button>
            <Link to="/caixa/fechar" className="botao">
              <Lock size={18} aria-hidden="true" />
              Fechar caixa
            </Link>
          </>
        }
      />

      {!ehHoje(sessao.abertaEm) && (
        <MensagemDeAviso>
          Este caixa foi aberto em {dataCurta(sessao.abertaEm)} e ainda não foi fechado. Feche-o para começar o dia de hoje
          com o caixa certo.
        </MensagemDeAviso>
      )}

      <section aria-label="Resumo do caixa" className="cartao kpis">
        <Kpi rotulo="Vendas" valor={reais(sessao.totalVendas)} detalhe="Vendas canceladas não contam" />
        <Kpi rotulo="No crediário" valor={reais(sessao.totalVendasNoCrediario)} detalhe="Parte a prazo; não entra no caixa" />
        <Kpi rotulo="Recebido do crediário" valor={reais(sessao.totalRecebidoCrediario)} detalhe="Pagamentos de parcelas" />
        <Kpi
          rotulo="Sangrias e suprimentos"
          valor={reaisComSinal(saldoMovimentos)}
          detalhe={`${reais(sessao.totalSangrias)} saíram · ${reais(sessao.totalSuprimentos)} entraram`}
        />
        {sessao.totalDevolvidoEmDinheiro > 0 && (
          <Kpi rotulo="Devoluções em dinheiro" valor={'− ' + reais(sessao.totalDevolvidoEmDinheiro)} detalhe="Saíram da gaveta para as clientes" />
        )}
      </section>

      <section className="cartao">
        <div className="cartao-titulo">
          <h2>Esperado agora em cada lugar</h2>
        </div>
        <div className="caixa-destinos">
          {sessao.destinos.map((d) => {
            const Icone = ICONE_DO_DESTINO[d.destino];
            return (
              <div key={d.destino} className="caixa-destino">
                <span className="icone-quadrado">
                  <Icone size={20} aria-hidden="true" />
                </span>
                <div>
                  <span className="ajuda caixa-destino-nome">{NOME_DO_DESTINO[d.destino]}</span>
                  <span className="caixa-destino-valor">{reais(d.esperado)}</span>
                  <span className="ajuda">{AJUDA_DO_DESTINO[d.destino]}</span>
                </div>
              </div>
            );
          })}
        </div>
      </section>

      <div className="caixa-colunas">
        <section className="cartao caixa-formas">
          <div className="cartao-titulo">
            <h2>Por forma de pagamento</h2>
          </div>
          <div className="rolagem">
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Forma</th>
                  <th scope="col">Vai para</th>
                  <th scope="col" className="numero">Vendas</th>
                  <th scope="col" className="numero">Crediário recebido</th>
                  <th scope="col" className="numero">Total</th>
                </tr>
              </thead>
              <tbody>
                {sessao.totaisPorForma.map((t) => (
                  <tr key={t.forma}>
                    <th scope="row">
                      <strong>{NOME_DA_FORMA[t.forma]}</strong>
                    </th>
                    <td>{t.destino ? NOME_DO_DESTINO[t.destino] : '—'}</td>
                    <td className="numero">{reais(t.vendas)}</td>
                    <td className="numero">{t.forma === 'CREDIARIO' ? '—' : reais(t.recebimentos)}</td>
                    <td className="numero">
                      <strong>{reais(t.valor)}</strong>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {sessao.totalDevolvidoEmDinheiro > 0 && (
            <p className="ajuda caixa-formas-nota">
              Na linha Dinheiro, as devoluções em dinheiro ({reais(sessao.totalDevolvidoEmDinheiro)}) já estão descontadas das vendas. O crédito da
              cliente não entra em nenhum lugar: é um valor que ela já tinha na loja.
            </p>
          )}
        </section>

        <SangriasESuprimentos
          sessao={sessao}
          tipo={tipo}
          aoMudarTipo={setTipo}
          campoValor={campoValor}
          nomeDa={nomeDa}
          aoRegistrar={aoAtualizar}
        />
      </div>
    </>
  );
}

function Kpi({ rotulo, valor, detalhe }: { rotulo: string; valor: string; detalhe: string }) {
  return (
    <div className="kpi">
      <span className="kpi-rotulo">{rotulo}</span>
      <span className="kpi-valor">{valor}</span>
      <span className="kpi-detalhe">{detalhe}</span>
    </div>
  );
}

interface PropsMovimentos {
  sessao: SessaoDeCaixa;
  tipo: TipoDeMovimento;
  aoMudarTipo: (t: TipoDeMovimento) => void;
  campoValor: React.RefObject<HTMLInputElement | null>;
  nomeDa: (id: number) => string;
  aoRegistrar: (s: SessaoDeCaixa) => void;
}

function SangriasESuprimentos({ sessao, tipo, aoMudarTipo, campoValor, nomeDa, aoRegistrar }: PropsMovimentos) {
  const [valor, setValor] = useState('');
  const [motivo, setMotivo] = useState('');
  const [erros, setErros] = useState<Record<string, string>>({});
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const nome = tipo === 'SANGRIA' ? 'sangria' : 'suprimento';
  const movimentos = [...sessao.movimentos].reverse();

  async function registrar(evento: FormEvent) {
    evento.preventDefault();
    const numero = lerValor(valor);
    const novosErros: Record<string, string> = {};
    if (numero === null || numero <= 0) novosErros.valor = 'Informe o valor.';
    if (!motivo.trim()) novosErros.motivo = 'Informe o motivo.';
    setErros(novosErros);
    setErro(null);
    if (Object.keys(novosErros).length > 0) return;

    setEnviando(true);
    try {
      aoRegistrar(await registrarMovimento(tipo, numero!, motivo.trim()));
      setValor('');
      setMotivo('');
    } catch (e) {
      if (e instanceof ErroDaApi) {
        setErros(e.campos);
        setErro(Object.keys(e.campos).length > 0 ? null : e.message);
      } else {
        setErro('Não foi possível registrar.');
      }
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section className="cartao caixa-movimentos">
      <div className="cartao-titulo">
        <h2>Sangrias e suprimentos</h2>
      </div>
      {movimentos.length === 0 ? (
        <p className="ajuda caixa-vazio">Nenhuma sangria ou suprimento neste caixa.</p>
      ) : (
        <div className="rolagem">
          <table className="tabela">
            <thead>
              <tr>
                <th scope="col">Hora</th>
                <th scope="col">Tipo</th>
                <th scope="col">Motivo</th>
                <th scope="col" className="numero">Valor</th>
                <th scope="col">Por</th>
              </tr>
            </thead>
            <tbody>
              {movimentos.map((m) => (
                <tr key={m.id}>
                  <td>{hora(m.registradoEm)}</td>
                  <td>
                    <span className={'chip ' + (m.tipo === 'SANGRIA' ? 'chip-vermelho' : 'chip-verde')}>
                      {m.tipo === 'SANGRIA' ? 'Sangria' : 'Suprimento'}
                    </span>
                  </td>
                  <td>{m.motivo}</td>
                  <td className="numero">
                    <strong>{reais(m.valor)}</strong>
                  </td>
                  <td>{nomeDa(m.registradoPor)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <form className="caixa-novo-movimento" onSubmit={registrar} noValidate>
        <div className="segmentado" role="group" aria-label="Tipo de movimento">
          <button type="button" aria-pressed={tipo === 'SANGRIA'} onClick={() => aoMudarTipo('SANGRIA')}>
            Sangria
          </button>
          <button type="button" aria-pressed={tipo === 'SUPRIMENTO'} onClick={() => aoMudarTipo('SUPRIMENTO')}>
            Suprimento
          </button>
        </div>
        <div className="caixa-novo-campos">
          <div className="campo-grupo">
            <label className="rotulo" htmlFor="mov-valor">
              Valor
            </label>
            <CampoDinheiro id="mov-valor" valor={valor} aoMudar={setValor} erro={erros.valor} campoRef={campoValor} />
            <ErroDoCampo id="mov-valor" erro={erros.valor} />
          </div>
          <div className="campo-grupo">
            <label className="rotulo" htmlFor="mov-motivo">
              Motivo
            </label>
            <input
              id="mov-motivo"
              className="campo"
              maxLength={200}
              placeholder={tipo === 'SANGRIA' ? 'Ex.: depósito no banco' : 'Ex.: mais moedas para troco'}
              aria-invalid={erros.motivo ? true : undefined}
              aria-describedby={erros.motivo ? 'mov-motivo-erro' : undefined}
              value={motivo}
              onChange={(e) => setMotivo(e.target.value)}
            />
            <ErroDoCampo id="mov-motivo" erro={erros.motivo} />
          </div>
        </div>
        <p className="ajuda">
          {tipo === 'SANGRIA'
            ? `Dinheiro que sai da gaveta. Não pode passar do esperado na gaveta (${reais(sessao.dinheiroEsperadoNaGaveta)}).`
            : 'Dinheiro que entra na gaveta sem ser venda, como moedas para troco.'}
        </p>
        {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
        <button type="submit" className="botao caixa-novo-botao" disabled={enviando}>
          {enviando ? 'Registrando…' : `Registrar ${nome}`}
        </button>
      </form>
    </section>
  );
}
