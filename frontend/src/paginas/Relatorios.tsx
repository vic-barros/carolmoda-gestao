import { FileSpreadsheet, FileText } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router';

import { NOME_DA_FORMA, NOME_DO_DESTINO, type FormaDePagamento } from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import {
  contasAReceber,
  enderecoDoMovimento,
  movimentoFinanceiro,
  relatorioDeVendas,
  type ContasAReceber,
  type MovimentoFinanceiro,
  type RelatorioDeVendas,
} from '../api/relatorios';
import { Cabecalho } from '../componentes/Cabecalho';
import { BarrasVerticais, type Barra } from '../componentes/Graficos';
import { MensagemDeErro } from '../componentes/Mensagens';
import { periodoDoAtalho, periodoValido, SeletorDePeriodo, type Periodo } from '../componentes/SeletorDePeriodo';
import { data, diaLocal, reais } from '../util/formato';
import './Relatorios.css';

type Aba = 'vendas' | 'movimento' | 'contas';
const FORMA_CURTA: Record<FormaDePagamento, string> = { ...NOME_DA_FORMA, CREDIARIO: 'Crediário' };
const plural = (n: number, um: string, varios: string) => `${n} ${n === 1 ? um : varios}`;
const erroDe = (e: unknown, padrao: string) => (e instanceof ErroDaApi ? e.message : padrao);
const porcento = (parte: number, total: number) => (total > 0 ? (parte / total) * 100 : 0);
const textoPorcento = (v: number) => v.toLocaleString('pt-BR', { maximumFractionDigits: 0 }) + '%';

/** Relatórios (RF31–RF33): vendas por período, movimento do caixa (com PDF e Excel) e contas a receber. */
export function Relatorios() {
  const [aba, setAba] = useState<Aba>('vendas');
  const [periodo, setPeriodo] = useState<Periodo>(() => {
    const [de, ate] = periodoDoAtalho('mes');
    return { atalho: 'mes', de, ate };
  });
  const [vendas, setVendas] = useState<RelatorioDeVendas | null>(null);
  const [movimento, setMovimento] = useState<MovimentoFinanceiro | null>(null);
  const [contas, setContas] = useState<ContasAReceber | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    if (!periodoValido(periodo)) return;
    setErro(null);
    Promise.all([relatorioDeVendas(periodo.de, periodo.ate), movimentoFinanceiro(periodo.de, periodo.ate)])
      .then(([v, m]) => {
        setVendas(v);
        setMovimento(m);
      })
      .catch((e) => setErro(erroDe(e, 'Não foi possível carregar o relatório.')));
  }, [periodo]);

  useEffect(() => {
    if (aba === 'contas') {
      contasAReceber()
        .then(setContas)
        .catch((e) => setErro(erroDe(e, 'Não foi possível carregar as contas a receber.')));
    }
  }, [aba]);

  const abas: [Aba, string][] = [
    ['vendas', 'Vendas'],
    ['movimento', 'Movimento do caixa'],
    ['contas', 'Contas a receber'],
  ];
  return (
    <>
      <Cabecalho titulo="Relatórios" subtitulo="Vendas, movimento do caixa e contas a receber" />
      <div className="relatorios-topo">
        <div role="tablist" aria-label="Relatório" className="relatorios-abas">
          {abas.map(([id, nome]) => (
            <button key={id} type="button" role="tab" aria-selected={aba === id} onClick={() => setAba(id)}>
              {nome}
            </button>
          ))}
        </div>
        {aba !== 'contas' && <SeletorDePeriodo periodo={periodo} aoMudar={setPeriodo} prefixo="relatorio" />}
      </div>
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      {aba === 'vendas' && vendas && movimento && <Vendas vendas={vendas} movimento={movimento} />}
      {aba === 'movimento' && movimento && <Movimento movimento={movimento} periodo={periodo} />}
      {aba === 'contas' && contas && <Contas contas={contas} />}
    </>
  );
}

function Kpi({ rotulo, valor, detalhe, classe }: { rotulo: string; valor: string; detalhe: string; classe?: string }) {
  return (
    <div className="kpi">
      <span className="kpi-rotulo">{rotulo}</span>
      <span className={'kpi-valor' + (classe ? ' ' + classe : '')}>{valor}</span>
      <span className="kpi-detalhe">{detalhe}</span>
    </div>
  );
}

function Vendas({ vendas, movimento }: { vendas: RelatorioDeVendas; movimento: MovimentoFinanceiro }) {
  const total = vendas.resumo.total;
  const noCrediario = vendas.porForma.find((f) => f.forma === 'CREDIARIO')?.valor ?? 0;
  const recebidas = movimento.entradas.filter((l) => l.tipo === 'RECEBIMENTO_CREDIARIO');
  const recebido = recebidas.reduce((s, l) => s + l.valor, 0);
  const pagamentos = recebidas.reduce((s, l) => s + l.quantidade, 0);
  const dias = vendas.porDia.length;
  const barras: Barra[] = vendas.porDia.map((d) => {
    const dt = diaLocal(d.data);
    return {
      chave: d.data,
      rotulo: dias > 16 ? String(dt.getDate()) : data(d.data).substring(0, 5),
      valor: d.total,
      dica: `${dt.toLocaleDateString('pt-BR', { weekday: 'short', day: '2-digit', month: '2-digit' })} · ${plural(d.quantidade, 'venda', 'vendas')}`,
    };
  });
  return (
    <>
      <section aria-label="Resumo de vendas" className="cartao kpis relatorios-kpis">
        <Kpi
          rotulo="Vendido no período"
          valor={reais(total)}
          detalhe={`${plural(vendas.resumo.quantidade, 'venda', 'vendas')}${vendas.resumo.canceladas ? ` · ${plural(vendas.resumo.canceladas, 'cancelada', 'canceladas')}` : ''}`}
        />
        <Kpi rotulo="Ticket médio" valor={vendas.ticketMedio === null ? '—' : reais(vendas.ticketMedio)} detalhe="Valor médio por venda" />
        <Kpi rotulo="No crediário" valor={reais(noCrediario)} detalhe={`${textoPorcento(porcento(noCrediario, total))} das vendas`} />
        <Kpi rotulo="Recebido do crediário" valor={reais(recebido)} detalhe={plural(pagamentos, 'pagamento', 'pagamentos')} classe="relatorios-verde" />
      </section>
      <div className="relatorios-colunas">
        <section className="cartao relatorios-tabela relatorios-larga">
          <div className="cartao-titulo">
            <h2>Vendas por forma de pagamento</h2>
          </div>
          <div className="rolagem">
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Forma</th>
                  <th scope="col" className="numero">Vendas</th>
                  <th scope="col" className="numero">Total</th>
                  <th scope="col">Parte do total</th>
                </tr>
              </thead>
              <tbody>
                {vendas.porForma.map((f) => {
                  const parte = porcento(f.valor, total);
                  return (
                    <tr key={f.forma}>
                      <th scope="row">{FORMA_CURTA[f.forma]}</th>
                      <td className="numero">{f.quantidade}</td>
                      <td className="numero">
                        <strong>{reais(f.valor)}</strong>
                      </td>
                      <td>
                        <div className="relatorios-parte">
                          <div aria-hidden="true">
                            <div style={{ width: `${parte}%` }} />
                          </div>
                          <span>{textoPorcento(parte)}</span>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
              <tfoot>
                <tr>
                  <th scope="row">Total</th>
                  <td className="numero">{vendas.resumo.quantidade}</td>
                  <td className="numero">{reais(total)}</td>
                  <td>100%</td>
                </tr>
              </tfoot>
            </table>
          </div>
          <p className="ajuda relatorios-nota">Uma venda paga com duas formas conta nas duas.</p>
        </section>
        <section className="cartao relatorios-tabela relatorios-estreita">
          <div className="cartao-titulo">
            <h2>Por vendedora</h2>
          </div>
          {vendas.porUsuaria.length === 0 ? (
            <p className="ajuda relatorios-nota">Nenhuma venda no período.</p>
          ) : (
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Quem vendeu</th>
                  <th scope="col" className="numero">Vendas</th>
                  <th scope="col" className="numero">Total</th>
                </tr>
              </thead>
              <tbody>
                {vendas.porUsuaria.map((u) => (
                  <tr key={u.idUsuaria}>
                    <th scope="row">{u.nome}</th>
                    <td className="numero">{u.quantidade}</td>
                    <td className="numero">
                      <strong>{reais(u.total)}</strong>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      </div>
      {dias > 1 && dias <= 62 && (
        <section className="cartao relatorios-secao">
          <h2>Vendas por dia</h2>
          <BarrasVerticais barras={barras} titulo="Vendas por dia no período" />
        </section>
      )}
    </>
  );
}

function Movimento({ movimento: m, periodo }: { movimento: MovimentoFinanceiro; periodo: Periodo }) {
  const linhas = (lista: MovimentoFinanceiro['entradas'], saida: boolean) =>
    lista.map((l, i) => (
      <tr key={l.tipo + i}>
        <th scope="row">{l.descricao}</th>
        <td>{NOME_DO_DESTINO[l.destino]}</td>
        <td className="numero">{l.quantidade}</td>
        <td className={'numero' + (saida ? ' relatorios-vermelho' : '')}>
          <strong>{(saida ? '− ' : '') + reais(l.valor)}</strong>
        </td>
      </tr>
    ));
  return (
    <>
      <section aria-label="Resumo do movimento" className="cartao kpis relatorios-kpis">
        <Kpi rotulo="Entradas" valor={reais(m.totalEntradas)} detalhe="Vendas, crediário recebido e suprimentos" classe="relatorios-verde" />
        <Kpi rotulo="Saídas" valor={reais(m.totalSaidas)} detalhe="Sangrias e estornos" classe="relatorios-vermelho" />
        <Kpi rotulo="Saldo" valor={reais(m.saldo)} detalhe="Entradas − saídas" />
        <Kpi rotulo="Vendido a prazo" valor={reais(m.vendidoNoCrediario)} detalhe="No crediário; não entra no caixa" />
      </section>
      <div className="relatorios-colunas">
        <section className="cartao relatorios-tabela relatorios-larga">
          <div className="cartao-titulo">
            <h2>Entradas e saídas</h2>
          </div>
          <div className="rolagem">
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Lançamento</th>
                  <th scope="col">Vai para</th>
                  <th scope="col" className="numero">Qtd.</th>
                  <th scope="col" className="numero">Valor</th>
                </tr>
              </thead>
              <tbody>
                {m.entradas.length + m.saidas.length === 0 && (
                  <tr>
                    <td colSpan={4} className="ajuda">
                      Nenhum lançamento no período.
                    </td>
                  </tr>
                )}
                {linhas(m.entradas, false)}
                {linhas(m.saidas, true)}
              </tbody>
            </table>
          </div>
        </section>
        <div className="relatorios-estreita relatorios-pilha">
          <section className="cartao relatorios-tabela">
            <div className="cartao-titulo">
              <h2>Por lugar</h2>
            </div>
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Lugar</th>
                  <th scope="col" className="numero">Saldo</th>
                </tr>
              </thead>
              <tbody>
                {m.porDestino.map((d) => (
                  <tr key={d.destino}>
                    <th scope="row">
                      {NOME_DO_DESTINO[d.destino]}
                      <span className="ajuda relatorios-sub">
                        entrou {reais(d.entradas)} · saiu {reais(d.saidas)}
                      </span>
                    </th>
                    <td className="numero">
                      <strong>{reais(d.saldo)}</strong>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <p className="ajuda relatorios-nota">O saldo de cada lugar não conta o troco inicial do caixa.</p>
          </section>
          <section className="cartao relatorios-secao">
            <h2>Exportar</h2>
            <p className="ajuda">Cada dia com os totais e a lista de lançamentos; no final, o total do período.</p>
            <div className="relatorios-exportar">
              <a
                className={'botao' + (periodoValido(periodo) ? '' : ' relatorios-desabilitado')}
                href={periodoValido(periodo) ? enderecoDoMovimento('pdf', periodo.de, periodo.ate) : undefined}
                target="_blank"
                rel="noreferrer"
              >
                <FileText size={18} aria-hidden="true" />
                Abrir PDF para imprimir
              </a>
              <a
                className={'botao botao-secundario' + (periodoValido(periodo) ? '' : ' relatorios-desabilitado')}
                href={periodoValido(periodo) ? enderecoDoMovimento('xlsx', periodo.de, periodo.ate) : undefined}
                download
              >
                <FileSpreadsheet size={18} aria-hidden="true" />
                Baixar Excel
              </a>
            </div>
          </section>
        </div>
      </div>
    </>
  );
}

const COR_DA_FAIXA: Record<ContasAReceber['faixas'][number]['faixa'], string> = {
  A_VENCER: 'chip-cinza',
  ATE_30_DIAS: 'chip-amarelo',
  DE_31_A_60_DIAS: 'chip-vermelho',
  MAIS_DE_60_DIAS: 'chip-vermelho',
};

function Contas({ contas: c }: { contas: ContasAReceber }) {
  return (
    <>
      <section aria-label="Resumo das contas a receber" className="cartao kpis relatorios-kpis">
        <Kpi rotulo="Total em aberto" valor={reais(c.totalEmAberto)} detalhe={plural(c.parcelas, 'parcela', 'parcelas')} />
        <Kpi rotulo="Já vencido" valor={reais(c.vencido)} detalhe={`${textoPorcento(porcento(c.vencido, c.totalEmAberto))} do total`} classe="relatorios-vermelho" />
        <Kpi rotulo="A vencer" valor={reais(c.aVencer)} detalhe="Inclui as que vencem hoje" />
        <Kpi rotulo="Clientes devendo" valor={String(c.clientesDevendo)} detalhe={`Posição de ${data(c.data)}`} />
      </section>
      <section className="cartao relatorios-tabela">
        <div className="cartao-titulo relatorios-titulo-linha">
          <div>
            <h2>Contas a receber hoje</h2>
            <span className="ajuda">Tudo o que as clientes ainda devem no crediário, por tempo de atraso</span>
          </div>
          <Link to="/crediario">Ver vencimentos</Link>
        </div>
        <table className="tabela">
          <thead>
            <tr>
              <th scope="col">Situação</th>
              <th scope="col" className="numero">Parcelas</th>
              <th scope="col" className="numero">Valor</th>
              <th scope="col">Parte do total</th>
            </tr>
          </thead>
          <tbody>
            {c.faixas.map((f) => {
              const parte = porcento(f.valor, c.totalEmAberto);
              return (
                <tr key={f.faixa}>
                  <th scope="row">
                    <span className={'chip ' + COR_DA_FAIXA[f.faixa]}>{f.descricao}</span>
                  </th>
                  <td className="numero">{f.parcelas}</td>
                  <td className="numero">
                    <strong>{reais(f.valor)}</strong>
                  </td>
                  <td>
                    <div className="relatorios-parte">
                      <div aria-hidden="true">
                        <div style={{ width: `${parte}%` }} />
                      </div>
                      <span>{textoPorcento(parte)}</span>
                    </div>
                  </td>
                </tr>
              );
            })}
          </tbody>
          <tfoot>
            <tr>
              <th scope="row">Total</th>
              <td className="numero">{c.parcelas}</td>
              <td className="numero">{reais(c.totalEmAberto)}</td>
              <td>100%</td>
            </tr>
          </tfoot>
        </table>
      </section>
    </>
  );
}
