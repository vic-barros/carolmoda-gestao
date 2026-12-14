import { HandCoins, Plus } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router';

import { ErroDaApi } from '../api/cliente';
import { buscarPainel, type AvisoDeParcela, type PainelDeVencimentos } from '../api/notificacoes';
import { resumoDeHoje, type ResumoDoDia } from '../api/relatorios';
import { BotaoLembrar } from '../componentes/BotaoLembrar';
import { Cabecalho } from '../componentes/Cabecalho';
import { MensagemDeErro } from '../componentes/Mensagens';
import { agoraLocal, data, dataCurta, ehHoje, hora, reais, telefone } from '../util/formato';
import './Crediario.css';

type Aba = 'vencidas' | 'hoje' | 'aVencer';

function situacao(a: AvisoDeParcela): { texto: string; cor: string } {
  if (a.situacao === 'VENCIDA') {
    return { texto: a.diasDeAtraso === 1 ? 'Vencida ontem' : `Vencida há ${a.diasDeAtraso} dias`, cor: 'chip-vermelho' };
  }
  if (a.situacao === 'VENCE_HOJE') return { texto: 'Vence hoje', cor: 'chip-amarelo' };
  return { texto: a.diasParaVencer === 1 ? 'Vence amanhã' : `Vence em ${a.diasParaVencer} dias`, cor: 'chip-cinza' };
}

function ultimoLembrete(em: string | null): string | null {
  if (!em) return null;
  if (ehHoje(em)) return `Lembrete enviado hoje, ${hora(em)}`;
  const ontem = new Date();
  ontem.setDate(ontem.getDate() - 1);
  if (new Date(em).toDateString() === ontem.toDateString()) return 'Lembrete enviado ontem';
  return `Lembrete enviado em ${dataCurta(em)}`;
}

const clientesDiferentes = (lista: AvisoDeParcela[]) => new Set(lista.map((a) => a.clienteId)).size;
const plural = (n: number, um: string, varios: string) => `${n} ${n === 1 ? um : varios}`;

/** Crediário (RF39–RF42): parcelas vencidas, que vencem hoje e a vencer, com o lembrete pelo WhatsApp. */
export function Crediario() {
  const [painel, setPainel] = useState<PainelDeVencimentos | null>(null);
  const [hoje, setHoje] = useState<ResumoDoDia | null>(null);
  const [aba, setAba] = useState<Aba>('vencidas');
  const [selecionado, setSelecionado] = useState<number | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    buscarPainel()
      .then((p) => {
        setPainel(p);
        if (p.vencidas.length === 0) setAba(p.vencemHoje.length > 0 ? 'hoje' : 'aVencer');
      })
      .catch((e) => setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar o crediário.'));
    resumoDeHoje().then(setHoje).catch(() => {});
  }, []);

  /** Marca na hora que o lembrete foi enviado, sem esperar recarregar. */
  function lembrou(aviso: AvisoDeParcela) {
    if (!painel) return;
    const agora = agoraLocal();
    const marcar = (l: AvisoDeParcela[]) => l.map((a) => (a.parcelaId === aviso.parcelaId ? { ...a, ultimoLembreteEm: agora } : a));
    setPainel({ ...painel, vencidas: marcar(painel.vencidas), vencemHoje: marcar(painel.vencemHoje), aVencer: marcar(painel.aVencer) });
    setSelecionado(aviso.parcelaId);
  }

  const hojeExtenso = new Date().toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long' });
  const cabecalho = (
    <Cabecalho
      titulo="Crediário"
      subtitulo={`Vencimentos e lembretes · ${hojeExtenso}`}
      acoes={
        <>
          <Link to="/clientes" className="botao botao-secundario">
            <HandCoins size={18} aria-hidden="true" />
            Receber pagamento
          </Link>
          <Link to="/venda" className="botao">
            <Plus size={18} aria-hidden="true" />
            Lançar venda
          </Link>
        </>
      }
    />
  );
  if (!painel) {
    return (
      <>
        {cabecalho}
        {erro ? <MensagemDeErro>{erro}</MensagemDeErro> : <p className="ajuda">Carregando…</p>}
      </>
    );
  }

  const listas: Record<Aba, AvisoDeParcela[]> = { vencidas: painel.vencidas, hoje: painel.vencemHoje, aVencer: painel.aVencer };
  const lista = listas[aba];
  const destaque = lista.find((a) => a.parcelaId === selecionado) ?? lista[0];
  const vazio: Record<Aba, string> = {
    vencidas: 'Nenhuma parcela vencida. 🎉',
    hoje: 'Nenhuma parcela vence hoje.',
    aVencer: `Nenhuma parcela vence nos próximos ${painel.diasDeAntecedencia} dias.`,
  };

  return (
    <>
      {cabecalho}
      <section aria-label="Resumo do crediário" className="cartao kpis">
        <div className="kpi">
          <span className="kpi-rotulo">Vencidas</span>
          <span className="kpi-valor crediario-vermelho">{reais(painel.totalVencido)}</span>
          <span className="kpi-detalhe">
            {plural(painel.vencidas.length, 'parcela', 'parcelas')} · {plural(clientesDiferentes(painel.vencidas), 'cliente', 'clientes')}
          </span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Vencem hoje</span>
          <span className="kpi-valor crediario-amarelo">{reais(painel.totalVenceHoje)}</span>
          <span className="kpi-detalhe">{plural(painel.vencemHoje.length, 'parcela', 'parcelas')}</span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">
            A vencer em {painel.diasDeAntecedencia} {painel.diasDeAntecedencia === 1 ? 'dia' : 'dias'}
          </span>
          <span className="kpi-valor">{reais(painel.totalAVencer)}</span>
          <span className="kpi-detalhe">{plural(painel.aVencer.length, 'parcela', 'parcelas')}</span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Recebido hoje</span>
          <span className="kpi-valor crediario-verde">{hoje ? reais(hoje.recebidoCrediario) : '—'}</span>
          <span className="kpi-detalhe">
            {hoje ? plural(hoje.pagamentosDeCrediario, 'pagamento de crediário', 'pagamentos de crediário') : ''}
          </span>
        </div>
      </section>

      <div className="crediario">
        <section className="cartao crediario-lista">
          <div className="crediario-topo">
            <h2>Parcelas do crediário</h2>
            <div role="tablist" aria-label="Filtrar parcelas" className="crediario-abas">
              {(
                [
                  ['vencidas', 'Vencidas'],
                  ['hoje', 'Hoje'],
                  ['aVencer', 'A vencer'],
                ] as [Aba, string][]
              ).map(([id, nome]) => (
                <button
                  key={id}
                  type="button"
                  role="tab"
                  aria-selected={aba === id}
                  className={id === 'vencidas' ? 'crediario-aba-vencidas' : ''}
                  onClick={() => {
                    setAba(id);
                    setSelecionado(null);
                  }}
                >
                  {nome} · {listas[id].length}
                </button>
              ))}
            </div>
          </div>
          {lista.length === 0 ? (
            <p className="ajuda crediario-vazio">{vazio[aba]}</p>
          ) : (
            <div className="rolagem">
              <table className="tabela">
                <thead>
                  <tr>
                    <th scope="col">Cliente</th>
                    <th scope="col">Parcela</th>
                    <th scope="col">Vencimento</th>
                    <th scope="col">Situação</th>
                    <th scope="col" className="numero">Valor</th>
                    <th scope="col" className="numero">Ações</th>
                  </tr>
                </thead>
                <tbody>
                  {lista.map((a) => {
                    const s = situacao(a);
                    const lembrete = ultimoLembrete(a.ultimoLembreteEm);
                    return (
                      <tr
                        key={a.parcelaId}
                        className={destaque?.parcelaId === a.parcelaId ? 'crediario-selecionada' : ''}
                        onMouseEnter={() => setSelecionado(a.parcelaId)}
                        onFocus={() => setSelecionado(a.parcelaId)}
                      >
                        <td>
                          <div className="crediario-cliente">
                            <Link to={`/clientes/${a.clienteId}`}>{a.nomeDaCliente}</Link>
                            <span className="ajuda">{telefone(a.telefone)}</span>
                          </div>
                        </td>
                        <td>
                          {a.numero}/{a.totalDeParcelas}
                        </td>
                        <td>{data(a.vencimento)}</td>
                        <td>
                          <span className={'chip ' + s.cor}>{s.texto}</span>
                        </td>
                        <td className="numero">
                          <strong>{reais(a.saldo)}</strong>
                        </td>
                        <td className="numero">
                          <div className="crediario-acoes">
                            <div>
                              <BotaoLembrar aviso={a} aoLembrar={lembrou} />
                              <Link to={`/clientes/${a.clienteId}/receber`} className="botao botao-secundario botao-pequeno">
                                <HandCoins size={16} aria-hidden="true" />
                                Receber
                              </Link>
                            </div>
                            {lembrete && <span className="ajuda">{lembrete}</span>}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <section className="cartao crediario-lateral">
          <h2>Lembrete pelo WhatsApp</h2>
          <p className="ajuda">O botão Lembrar abre o WhatsApp da loja com a mensagem pronta. Confira e toque em enviar.</p>
          {destaque ? (
            <>
              <span className="ajuda">Mensagem para {destaque.nomeDaCliente}:</span>
              <div className="crediario-balao">{destaque.mensagem}</div>
            </>
          ) : (
            <p className="ajuda">Nenhuma parcela nesta lista.</p>
          )}
          <Link to="/configuracoes">Editar o texto do lembrete</Link>
        </section>
      </div>
    </>
  );
}
