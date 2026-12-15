import { ChevronLeft, ChevronRight, Plus } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router';

import { caixaAtual, NOME_DA_FORMA, type FormaDePagamento, type SessaoDeCaixa } from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import { obterCliente } from '../api/clientes';
import { buscarPainel, type PainelDeVencimentos } from '../api/notificacoes';
import {
  resumoDoAno,
  resumoDoDia,
  resumoDoMes,
  type AnoDeVendas,
  type Comparacao,
  type MesDeVendas,
  type ResumoDoDia,
  type TotalPorFormaDeVenda,
} from '../api/relatorios';
import { Cabecalho } from '../componentes/Cabecalho';
import { BarrasHorizontais, BarrasVerticais, Variacao, type Barra } from '../componentes/Graficos';
import { MensagemDeErro } from '../componentes/Mensagens';
import { data, diaLocal, hora, isoDoDia, NOMES_DOS_MESES, reais, reaisCurto } from '../util/formato';
import './Inicio.css';

type Visao = 'dia' | 'mes' | 'comparar';
const FORMA_CURTA: Record<FormaDePagamento, string> = { ...NOME_DA_FORMA, CREDIARIO: 'Crediário' };
const DIAS_DA_SEMANA = ['D', 'S', 'T', 'Q', 'Q', 'S', 'S'];

const erroDe = (e: unknown, padrao: string) => (e instanceof ErroDaApi ? e.message : padrao);
const plural = (n: number, um: string, varios: string) => `${n} ${n === 1 ? um : varios}`;
const formas = (lista: TotalPorFormaDeVenda[]) =>
  lista.filter((f) => f.valor > 0).map((f) => ({ rotulo: FORMA_CURTA[f.forma], valor: f.valor, detalhe: plural(f.quantidade, 'venda', 'vendas') }));

/** Início (RF58–RF62): como foi o dia, o mês e a comparação com os períodos anteriores. */
export function Inicio() {
  const navegar = useNavigate();
  const hoje = isoDoDia(new Date());
  const [visao, setVisao] = useState<Visao>('dia');
  const [diaEscolhido, setDiaEscolhido] = useState(hoje);
  const [mesVisivel, setMesVisivel] = useState(() => ({ ano: new Date().getFullYear(), mes: new Date().getMonth() + 1 }));
  const [dia, setDia] = useState<ResumoDoDia | null>(null);
  const [mes, setMes] = useState<MesDeVendas | null>(null);
  const [ano, setAno] = useState<AnoDeVendas | null>(null);
  const [nomes, setNomes] = useState<Record<number, string>>({});
  const [painel, setPainel] = useState<PainelDeVencimentos | null>(null);
  const [caixa, setCaixa] = useState<SessaoDeCaixa | null | undefined>(undefined);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    buscarPainel().then(setPainel).catch(() => {});
    caixaAtual().then(setCaixa).catch(() => setCaixa(null));
  }, []);

  useEffect(() => {
    resumoDoDia(diaEscolhido)
      .then(async (d) => {
        setDia(d);
        const ids = [...new Set(d.vendas.vendas.map((v) => v.clienteId).filter((id): id is number => id !== null))];
        const pares = await Promise.all(ids.map((id) => obterCliente(id).then((c) => [id, c.nome] as const).catch(() => [id, ''] as const)));
        setNomes((atual) => ({ ...atual, ...Object.fromEntries(pares) }));
      })
      .catch((e) => setErro(erroDe(e, 'Não foi possível carregar as vendas do dia.')));
  }, [diaEscolhido]);

  useEffect(() => {
    resumoDoMes(mesVisivel.ano, mesVisivel.mes)
      .then(setMes)
      .catch((e) => setErro(erroDe(e, 'Não foi possível carregar o mês.')));
  }, [mesVisivel]);

  useEffect(() => {
    if (visao === 'mes' && ano?.ano !== mesVisivel.ano) {
      resumoDoAno(mesVisivel.ano).then(setAno).catch(() => {});
    }
  }, [visao, mesVisivel.ano, ano?.ano]);

  function abrirDia(iso: string) {
    setDiaEscolhido(iso);
    setVisao('dia');
  }

  const extenso = new Date().toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long' });
  const situacaoDoCaixa = caixa === undefined ? '' : caixa ? ` · caixa aberto desde ${hora(caixa.abertaEm)}` : ' · caixa fechado';
  const nomeDoMes = `${NOMES_DOS_MESES[mesVisivel.mes - 1]} de ${mesVisivel.ano}`;

  return (
    <>
      <Cabecalho
        titulo="Início"
        subtitulo={extenso.charAt(0).toUpperCase() + extenso.slice(1) + situacaoDoCaixa}
        acoes={
          <>
            <div className="segmentado inicio-visoes" role="tablist" aria-label="Visão">
              {(
                [
                  ['dia', 'Dia'],
                  ['mes', 'Mês'],
                  ['comparar', 'Comparar'],
                ] as [Visao, string][]
              ).map(([id, nome]) => (
                <button key={id} type="button" role="tab" aria-selected={visao === id} aria-pressed={visao === id} onClick={() => setVisao(id)}>
                  {nome}
                </button>
              ))}
            </div>
            <Link to="/venda" className="botao">
              <Plus size={18} aria-hidden="true" />
              Lançar venda
            </Link>
          </>
        }
      />
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      <div className="inicio">
        <div className="inicio-principal">
          {visao === 'dia' && dia && <VisaoDoDia dia={dia} hoje={diaEscolhido === hoje} nomes={nomes} aoVoltarParaHoje={() => setDiaEscolhido(hoje)} />}
          {visao === 'mes' && mes && (
            <VisaoDoMes
              mes={mes}
              ano={ano}
              diaEscolhido={diaEscolhido}
              nomeDoMes={nomeDoMes}
              aoAbrirDia={abrirDia}
              aoAbrirMes={(m) => setMesVisivel({ ano: mesVisivel.ano, mes: m })}
            />
          )}
          {visao === 'comparar' && mes && <VisaoComparar mes={mes} nomeDoMes={nomeDoMes} />}
        </div>
        <div className="inicio-lateral">
          <Calendario
            mes={mes}
            mesVisivel={mesVisivel}
            nomeDoMes={nomeDoMes}
            hoje={hoje}
            diaEscolhido={diaEscolhido}
            aoMudarMes={(delta) => {
              const d = new Date(mesVisivel.ano, mesVisivel.mes - 1 + delta, 1);
              setMesVisivel({ ano: d.getFullYear(), mes: d.getMonth() + 1 });
            }}
            aoAbrirDia={abrirDia}
          />
          {painel && (
            <section className="cartao inicio-crediario">
              <h2>Crediário hoje</h2>
              <div className={'inicio-crediario-linha' + (painel.vencidas.length > 0 ? ' inicio-vermelho' : '')}>
                <span>{plural(painel.vencidas.length, 'parcela vencida', 'parcelas vencidas')}</span>
                <strong>{reais(painel.totalVencido)}</strong>
              </div>
              <div className={'inicio-crediario-linha' + (painel.vencemHoje.length > 0 ? ' inicio-amarelo' : '')}>
                <span>{plural(painel.vencemHoje.length, 'vence hoje', 'vencem hoje')}</span>
                <strong>{reais(painel.totalVenceHoje)}</strong>
              </div>
              <div className="inicio-crediario-linha">
                <span>
                  {plural(painel.aVencer.length, 'vence', 'vencem')} nos próximos {painel.diasDeAntecedencia} dias
                </span>
                <strong>{reais(painel.totalAVencer)}</strong>
              </div>
              <button type="button" className="inicio-link" onClick={() => navegar('/crediario')}>
                Ver vencimentos
              </button>
            </section>
          )}
        </div>
      </div>
    </>
  );
}

function Kpi({ rotulo, valor, detalhe }: { rotulo: string; valor: string; detalhe: React.ReactNode }) {
  return (
    <div className="kpi">
      <span className="kpi-rotulo">{rotulo}</span>
      <span className="kpi-valor">{valor}</span>
      <span className="kpi-detalhe">{detalhe}</span>
    </div>
  );
}

function VisaoDoDia({ dia, hoje, nomes, aoVoltarParaHoje }: { dia: ResumoDoDia; hoje: boolean; nomes: Record<number, string>; aoVoltarParaHoje: () => void }) {
  const rotuloDoDia = hoje ? 'hoje' : data(dia.data);
  const vendas = dia.vendas.vendas;
  const canceladas = vendas.filter((v) => v.situacao === 'CANCELADA').length;
  return (
    <>
      {!hoje && (
        <div className="inicio-outro-dia">
          <span>
            Mostrando {diaLocal(dia.data).toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long' })}
          </span>
          <button type="button" className="botao botao-secundario botao-pequeno" onClick={aoVoltarParaHoje}>
            Voltar para hoje
          </button>
        </div>
      )}
      <section aria-label="Resumo do dia" className="cartao kpis">
        <Kpi
          rotulo={`Vendido ${rotuloDoDia}`}
          valor={reais(dia.totalVendido)}
          detalhe={<Variacao valor={dia.semanaAnterior.variacaoPercentual} sufixo="vs. semana passada" />}
        />
        <Kpi rotulo="Vendas" valor={String(dia.quantidade)} detalhe={canceladas > 0 ? plural(canceladas, 'cancelada, não conta', 'canceladas, não contam') : 'Nenhuma cancelada'} />
        <Kpi rotulo="Ticket médio" valor={dia.ticketMedio === null ? '—' : reais(dia.ticketMedio)} detalhe="Valor médio por venda" />
        <Kpi rotulo="Recebido do crediário" valor={reais(dia.recebidoCrediario)} detalhe={plural(dia.pagamentosDeCrediario, 'pagamento', 'pagamentos')} />
      </section>
      <section className="cartao inicio-secao">
        <h2>Por forma de pagamento</h2>
        <BarrasHorizontais itens={formas(dia.porForma)} />
      </section>
      <section className="cartao inicio-tabela">
        <div className="cartao-titulo inicio-titulo-linha">
          <h2>Vendas de {rotuloDoDia}</h2>
          <span className="ajuda">{plural(dia.quantidade, 'venda', 'vendas')} · {reais(dia.totalVendido)}</span>
        </div>
        {vendas.length === 0 ? (
          <p className="ajuda inicio-vazio">{hoje ? 'Nenhuma venda hoje ainda.' : 'Nenhuma venda neste dia.'}</p>
        ) : (
          <div className="rolagem">
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Hora</th>
                  <th scope="col">Descrição</th>
                  <th scope="col">Cliente</th>
                  <th scope="col">Pagamento</th>
                  <th scope="col" className="numero">Valor</th>
                </tr>
              </thead>
              <tbody>
                {vendas.map((v) => {
                  const cancelada = v.situacao === 'CANCELADA';
                  return (
                    <tr key={v.id} className={cancelada ? 'inicio-cancelada' : ''}>
                      <td>{hora(v.registradaEm)}</td>
                      <td>
                        <Link to={`/vendas/${v.id}`}>{v.descricao || `Venda nº ${v.id}`}</Link>
                        {cancelada && <span className="chip chip-cinza inicio-chip">Cancelada</span>}
                      </td>
                      <td>{v.clienteId ? nomes[v.clienteId] ?? '' : '—'}</td>
                      <td>
                        {v.pagamentos
                          .map((p) => FORMA_CURTA[p.forma] + (p.parcelasNoCartao && p.parcelasNoCartao > 1 ? ` ${p.parcelasNoCartao}x` : ''))
                          .join(' + ')}
                      </td>
                      <td className="numero">{cancelada ? <s>{reais(v.valorTotal)}</s> : <strong>{reais(v.valorTotal)}</strong>}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  );
}

interface PropsMes {
  mes: MesDeVendas;
  ano: AnoDeVendas | null;
  diaEscolhido: string;
  nomeDoMes: string;
  aoAbrirDia: (iso: string) => void;
  aoAbrirMes: (mes: number) => void;
}

function VisaoDoMes({ mes, ano, diaEscolhido, nomeDoMes, aoAbrirDia, aoAbrirMes }: PropsMes) {
  const hoje = isoDoDia(new Date());
  const barrasDoMes: Barra[] = mes.porDia.map((d) => {
    const dt = diaLocal(d.data);
    return {
      chave: d.data,
      rotulo: String(dt.getDate()),
      valor: d.total,
      dica: `${dt.toLocaleDateString('pt-BR', { weekday: 'short', day: '2-digit', month: '2-digit' })} · ${plural(d.quantidade, 'venda', 'vendas')}`,
      destaque: d.data === diaEscolhido,
      apagada: d.data > hoje || (dt.getDay() === 0 && d.total === 0),
      aoClicar: d.data <= hoje ? () => aoAbrirDia(d.data) : undefined,
    };
  });
  const barrasDoAno: Barra[] =
    ano?.meses.map((m) => ({
      chave: String(m.mes),
      rotulo: NOMES_DOS_MESES[m.mes - 1].substring(0, 3),
      valor: m.total,
      dica: `${NOMES_DOS_MESES[m.mes - 1]}${m.parcial ? ' (até hoje)' : ''} · ${plural(m.quantidade, 'venda', 'vendas')}`,
      destaque: m.mes === mes.mes,
      apagada: m.futuro,
      aoClicar: m.futuro ? undefined : () => aoAbrirMes(m.mes),
    })) ?? [];
  const ateDia = diaLocal(mes.ate).getDate();
  return (
    <>
      <section aria-label="Resumo do mês" className="cartao kpis">
        <Kpi
          rotulo={`Vendido em ${NOMES_DOS_MESES[mes.mes - 1]}${mes.parcial ? ` (1 a ${ateDia})` : ''}`}
          valor={reais(mes.total)}
          detalhe={<Variacao valor={mes.mesAnterior.variacaoPercentual} sufixo="vs. mês passado" />}
        />
        <Kpi rotulo="Vendas" valor={String(mes.quantidade)} detalhe={`Ticket médio ${mes.ticketMedio === null ? '—' : reais(mes.ticketMedio)}`} />
        <Kpi rotulo="Média por dia" valor={mes.mediaPorDiaComVenda === null ? '—' : reais(mes.mediaPorDiaComVenda)} detalhe={plural(mes.diasComVenda, 'dia com venda', 'dias com venda')} />
        <Kpi rotulo="Melhor dia" valor={mes.melhorDia ? data(mes.melhorDia.data).substring(0, 5) : '—'} detalhe={mes.melhorDia ? reais(mes.melhorDia.total) : 'Sem vendas'} />
      </section>
      <section className="cartao inicio-secao">
        <div className="inicio-titulo-linha">
          <h2>Vendas por dia em {nomeDoMes}</h2>
          <span className="ajuda">Clique em um dia para ver as vendas</span>
        </div>
        <BarrasVerticais barras={barrasDoMes} titulo={`Vendas por dia em ${nomeDoMes}`} />
        <span className="ajuda">Domingos sem venda ficam sem barra. Barra escura: dia escolhido.</span>
      </section>
      <section className="cartao inicio-secao">
        <h2>Por forma de pagamento no mês</h2>
        <BarrasHorizontais itens={formas(mes.porForma)} />
      </section>
      <section className="cartao inicio-secao">
        <div className="inicio-titulo-linha">
          <h2>Evolução das vendas em {mes.ano}</h2>
          {ano && <span className="ajuda">{reais(ano.total)} no ano · {plural(ano.quantidade, 'venda', 'vendas')}</span>}
        </div>
        {ano ? <BarrasVerticais barras={barrasDoAno} titulo={`Vendas por mês em ${mes.ano}`} altura={160} /> : <p className="ajuda">Carregando…</p>}
      </section>
    </>
  );
}

function CartaoComparacao({ titulo, comparacao }: { titulo: string; comparacao: Comparacao }) {
  return (
    <div className="kpi">
      <span className="kpi-rotulo">{titulo}</span>
      <span className="kpi-valor">{reais(comparacao.total)}</span>
      <span className="kpi-detalhe">
        {data(comparacao.de).substring(0, 5)} a {data(comparacao.ate)}
      </span>
      <span className="kpi-detalhe">
        <Variacao valor={comparacao.variacaoPercentual} sufixo="este mês" />
      </span>
    </div>
  );
}

function VisaoComparar({ mes, nomeDoMes }: { mes: MesDeVendas; nomeDoMes: string }) {
  const ateDia = diaLocal(mes.ate).getDate();
  return (
    <>
      <section aria-label="Comparações" className="cartao kpis">
        <Kpi rotulo={nomeDoMes} valor={reais(mes.total)} detalhe={mes.parcial ? `Dias 1 a ${ateDia}` : 'Mês inteiro'} />
        <CartaoComparacao titulo="Mês passado, mesmo período" comparacao={mes.mesAnterior} />
        <CartaoComparacao titulo="Ano passado, mesmo período" comparacao={mes.mesmoMesAnoAnterior} />
      </section>
      <section className="cartao inicio-tabela">
        <div className="cartao-titulo">
          <h2>Por forma de pagamento</h2>
          <span className="ajuda">
            {nomeDoMes}
            {mes.parcial ? ` até o dia ${ateDia}` : ''}, comparado com o mesmo período do mês passado e do ano passado
          </span>
        </div>
        <div className="rolagem">
          <table className="tabela">
            <thead>
              <tr>
                <th scope="col">Forma de pagamento</th>
                <th scope="col" className="numero">Este mês</th>
                <th scope="col" className="numero">Mês passado</th>
                <th scope="col" className="numero">Variação</th>
                <th scope="col" className="numero">Ano passado</th>
                <th scope="col" className="numero">Variação</th>
              </tr>
            </thead>
            <tbody>
              {mes.formasComparadas.map((f) => (
                <tr key={f.forma}>
                  <th scope="row">{FORMA_CURTA[f.forma]}</th>
                  <td className="numero">
                    <strong>{reais(f.atual)}</strong>
                  </td>
                  <td className="numero">{reais(f.mesAnterior)}</td>
                  <td className="numero">
                    <Variacao valor={f.variacaoMesAnterior} />
                  </td>
                  <td className="numero">{reais(f.anoAnterior)}</td>
                  <td className="numero">
                    <Variacao valor={f.variacaoAnoAnterior} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}

interface PropsCalendario {
  mes: MesDeVendas | null;
  mesVisivel: { ano: number; mes: number };
  nomeDoMes: string;
  hoje: string;
  diaEscolhido: string;
  aoMudarMes: (delta: number) => void;
  aoAbrirDia: (iso: string) => void;
}

/** Calendário do mês com a cor de cada dia mais escura conforme vendeu mais. */
function Calendario({ mes, mesVisivel, nomeDoMes, hoje, diaEscolhido, aoMudarMes, aoAbrirDia }: PropsCalendario) {
  const primeiro = new Date(mesVisivel.ano, mesVisivel.mes - 1, 1);
  const vazios = primeiro.getDay();
  const porDia = new Map(mes?.porDia.map((d) => [d.data, d]) ?? []);
  const maior = Math.max(0, ...(mes?.porDia.map((d) => d.total) ?? [0]));
  const diasNoMes = new Date(mesVisivel.ano, mesVisivel.mes, 0).getDate();
  const ehMesAtual = isoDoDia(primeiro).substring(0, 7) === hoje.substring(0, 7);
  const nivel = (v: number) => (v <= 0 || maior === 0 ? 0 : v / maior < 0.34 ? 1 : v / maior < 0.67 ? 2 : 3);
  return (
    <section className="cartao inicio-calendario">
      <div className="inicio-cal-topo">
        <button type="button" aria-label="Mês anterior" onClick={() => aoMudarMes(-1)}>
          <ChevronLeft size={18} aria-hidden="true" />
        </button>
        <h2>{nomeDoMes.charAt(0).toUpperCase() + nomeDoMes.slice(1)}</h2>
        <button type="button" aria-label="Próximo mês" disabled={ehMesAtual} onClick={() => aoMudarMes(1)}>
          <ChevronRight size={18} aria-hidden="true" />
        </button>
      </div>
      <div className="inicio-cal-grade">
        {DIAS_DA_SEMANA.map((d, i) => (
          <span key={i} className="inicio-cal-semana" aria-hidden="true">
            {d}
          </span>
        ))}
        {Array.from({ length: vazios }, (_, i) => (
          <span key={'v' + i} />
        ))}
        {Array.from({ length: diasNoMes }, (_, i) => {
          const iso = isoDoDia(new Date(mesVisivel.ano, mesVisivel.mes - 1, i + 1));
          const d = porDia.get(iso);
          const futuro = iso > hoje;
          const valor = d?.total ?? 0;
          return (
            <button
              key={iso}
              type="button"
              disabled={futuro}
              className={`inicio-cal-dia inicio-nivel-${nivel(valor)}` + (iso === diaEscolhido ? ' inicio-cal-escolhido' : '') + (iso === hoje ? ' inicio-cal-hoje' : '')}
              aria-label={`${data(iso)}: ${reais(valor)}`}
              onClick={() => aoAbrirDia(iso)}
            >
              <span>{i + 1}</span>
              {valor > 0 && <small>{reaisCurto(valor)}</small>}
            </button>
          );
        })}
      </div>
      <div className="inicio-cal-legenda" aria-hidden="true">
        <span className="inicio-nivel-0" />
        <span className="inicio-nivel-1" />
        <span className="inicio-nivel-2" />
        <span className="inicio-nivel-3" />
        <span>menos → mais vendas</span>
      </div>
    </section>
  );
}
