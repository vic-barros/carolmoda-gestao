import { Check, HandCoins, Pencil, Ticket, Undo2, UserCheck, UserX, UsersRound } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';

import { NOME_DA_FORMA } from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import { inativarCliente, reativarCliente } from '../api/clientes';
import {
  creditoDaCliente,
  estornarRecebimento,
  extratoDaCliente,
  obterFamilia,
  type ContaResumo,
  type CreditoDaCliente,
  type ExtratoDaCliente,
  type RecebimentoResumo,
} from '../api/crediario';
import { buscarPainel, type AvisoDeParcela } from '../api/notificacoes';
import { useNomesDasUsuarias } from '../api/usuarios';
import { obterVenda } from '../api/vendas';
import { BotaoLembrar } from '../componentes/BotaoLembrar';
import { Cabecalho } from '../componentes/Cabecalho';
import { FormularioDeCliente } from '../componentes/FormularioDeCliente';
import { MensagemDeAviso, MensagemDeErro, MensagemDeSucesso } from '../componentes/Mensagens';
import { SituacaoDaParcela } from '../componentes/SituacaoDaParcela';
import { cpfParcial, data, dataHora, mesEAno, reais, reaisComSinal, telefone } from '../util/formato';
import './FichaDaCliente.css';

const FORMA_CURTA = { ...NOME_DA_FORMA, CREDIARIO: 'Crediário' };
const NOVENTA_DIAS = 90 * 24 * 60 * 60 * 1000;

/** Ficha da cliente no crediário (RF21): o que deve, compras, parcelas, pagamentos e estornos. */
export function FichaDaCliente() {
  const id = Number(useParams().id);
  const nomeDa = useNomesDasUsuarias();
  const [extrato, setExtrato] = useState<ExtratoDaCliente | null>(null);
  const [familia, setFamilia] = useState<{ id: number; nome: string } | null>(null);
  const [descricoes, setDescricoes] = useState<Record<number, string | null>>({});
  const [aviso, setAviso] = useState<AvisoDeParcela | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [mensagem, setMensagem] = useState<string | null>(null);
  const [editando, setEditando] = useState(false);
  const [credito, setCredito] = useState<CreditoDaCliente | null>(null);

  const carregar = useCallback(async () => {
    try {
      const novo = await extratoDaCliente(id);
      setExtrato(novo);
      setErro(null);
      setCredito(await creditoDaCliente(id).catch(() => null));
      const fam = novo.cliente.familiaId;
      setFamilia(fam ? await obterFamilia(fam).then((f) => ({ id: f.id, nome: f.nome })).catch(() => null) : null);
      const painel = await buscarPainel().catch(() => null);
      const daCliente = painel ? [...painel.vencidas, ...painel.vencemHoje, ...painel.aVencer].filter((a) => a.clienteId === id) : [];
      setAviso(daCliente[0] ?? null);
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar a ficha.');
    }
  }, [id]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  // A descrição ("2 blusas e 1 sandália") fica na venda; busca só das compras ainda abertas.
  // As compras do papel já trazem a descrição e não têm venda.
  useEffect(() => {
    if (!extrato) return;
    const faltam = extrato.contas
      .filter((c) => c.situacao === 'ABERTA')
      .flatMap((c) => (c.vendaId !== null && !(c.vendaId in descricoes) ? [c.vendaId] : []));
    if (faltam.length === 0) return;
    Promise.all(faltam.map((vendaId) => obterVenda(vendaId).then((v) => [vendaId, v.descricao] as const).catch(() => [vendaId, null] as const))).then(
      (pares) => setDescricoes((atuais) => ({ ...atuais, ...Object.fromEntries(pares) })),
    );
  }, [extrato, descricoes]);

  if (!extrato) {
    return (
      <>
        <Cabecalho titulo="Ficha da cliente" voltar={{ para: '/clientes', texto: 'Clientes' }} subtitulo={erro ? undefined : 'Carregando…'} />
        {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      </>
    );
  }

  const c = extrato.cliente;
  const abertas = extrato.contas.filter((k) => k.situacao === 'ABERTA');
  const encerradas = extrato.contas.filter((k) => k.situacao !== 'ABERTA');
  const parcelasEmAberto = abertas.flatMap((k) => k.parcelas).filter((p) => p.saldo > 0);
  const vencidas = parcelasEmAberto.filter((p) => p.situacao === 'VENCIDA');
  const maiorAtraso = Math.max(0, ...vencidas.map((p) => p.diasDeAtraso));
  const proxima = parcelasEmAberto
    .filter((p) => p.situacao !== 'VENCIDA')
    .sort((a, b) => a.vencimento.localeCompare(b.vencimento))[0];
  const contaDaProxima = proxima ? abertas.find((k) => k.parcelas.some((p) => p.id === proxima.id)) : undefined;
  const recentes = extrato.recebimentos.filter((r) => !r.estornadoEm && Date.now() - new Date(r.recebidoEm).getTime() <= NOVENTA_DIAS);
  const pagoRecente = recentes.reduce((s, r) => s + r.valor, 0);

  async function mudarSituacao() {
    setErro(null);
    try {
      if (c.ativo) {
        await inativarCliente(c.id);
        setMensagem('Cliente inativada. Ela sai da busca, mas o histórico continua guardado.');
      } else {
        await reativarCliente(c.id);
        setMensagem('Cliente reativada.');
      }
      await carregar();
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível mudar a situação da cliente.');
    }
  }

  const subtitulo = [
    telefone(c.telefone),
    c.cpf ? 'CPF ' + cpfParcial(c.cpf) : null,
    c.endereco,
    'cliente desde ' + mesEAno(c.criadoEm),
  ]
    .filter(Boolean)
    .join(' · ');

  return (
    <>
      <Cabecalho
        titulo={c.nome}
        subtitulo={subtitulo}
        voltar={{ para: '/clientes', texto: 'Clientes' }}
        acoes={
          <>
            {familia && (
              <Link to={`/familias/${familia.id}`} className="chip chip-marrom ficha-familia">
                <UsersRound size={14} aria-hidden="true" />
                {familia.nome}
              </Link>
            )}
            <button type="button" className="botao botao-secundario" onClick={() => setEditando(true)}>
              <Pencil size={18} aria-hidden="true" />
              Editar
            </button>
            {aviso && <BotaoLembrar aviso={aviso} aoLembrar={() => setMensagem('Lembrete aberto no WhatsApp. Confira a mensagem e envie por lá.')} />}
            {extrato.saldoDevedor > 0 && (
              <Link to={`/clientes/${c.id}/receber`} className="botao">
                <HandCoins size={18} aria-hidden="true" />
                Receber pagamento
              </Link>
            )}
          </>
        }
      />

      {!c.ativo && <MensagemDeAviso>Esta cliente está inativa: não aparece na busca da venda.</MensagemDeAviso>}
      {mensagem && <MensagemDeSucesso>{mensagem}</MensagemDeSucesso>}
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      {c.observacoes && <p className="ficha-observacoes">{c.observacoes}</p>}

      {editando && (
        <section className="cartao ficha-editar">
          <FormularioDeCliente
            cliente={c}
            aoCancelar={() => setEditando(false)}
            aoSalvar={(atualizada) => {
              setExtrato({ ...extrato, cliente: atualizada });
              setEditando(false);
              setMensagem('Dados da cliente atualizados.');
              carregar();
            }}
          />
        </section>
      )}

      <section aria-label="Resumo do crediário" className="cartao kpis">
        <div className="kpi">
          <span className="kpi-rotulo">Deve no total</span>
          <span className="kpi-valor">{reais(extrato.saldoDevedor)}</span>
          <span className="kpi-detalhe">
            {abertas.length === 0 ? 'Nada em aberto' : `${abertas.length} ${abertas.length === 1 ? 'compra em aberto' : 'compras em aberto'}`}
          </span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Vencido</span>
          <span className={'kpi-valor' + (extrato.totalVencido > 0 ? ' ficha-vermelho' : '')}>{reais(extrato.totalVencido)}</span>
          <span className="kpi-detalhe">
            {vencidas.length === 0
              ? 'Nenhuma parcela vencida'
              : `${vencidas.length} ${vencidas.length === 1 ? 'parcela' : 'parcelas'} · ${maiorAtraso} ${maiorAtraso === 1 ? 'dia' : 'dias'} de atraso`}
          </span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Próximo vencimento</span>
          <span className="kpi-valor">{proxima ? data(proxima.vencimento) : '—'}</span>
          <span className="kpi-detalhe">
            {proxima && contaDaProxima
              ? `${reais(proxima.saldo)} da ${proxima.numero}/${contaDaProxima.parcelas.length}`
              : 'Nenhuma parcela a vencer'}
          </span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Pagou nos últimos 90 dias</span>
          <span className="kpi-valor">{reais(pagoRecente)}</span>
          <span className="kpi-detalhe">
            {recentes.length} {recentes.length === 1 ? 'pagamento' : 'pagamentos'}
          </span>
        </div>
      </section>

      <h2 className="ficha-secao">Compras no crediário</h2>
      {extrato.contas.length === 0 && <p className="ajuda">Esta cliente ainda não comprou no crediário.</p>}
      {abertas.map((k) => (
        <CompraAberta key={k.id} conta={k} descricao={k.vendaId === null ? k.descricao : descricoes[k.vendaId]} />
      ))}
      {encerradas.map((k) => (
        <section key={k.id} className="cartao ficha-compra-encerrada">
          <div>
            <h3>
              Compra de {data(k.dataDaCompra)} · {reais(k.valorTotal)} em {k.parcelas.length}x
            </h3>
            {k.vendaId === null ? (
              <span className="ajuda">Da ficha em papel</span>
            ) : (
              <Link to={`/vendas/${k.vendaId}`} className="ajuda">
                Ver comprovante
              </Link>
            )}
          </div>
          {k.situacao === 'QUITADA' ? (
            <span className="chip chip-verde">
              <Check size={12} aria-hidden="true" />
              Quitada
            </span>
          ) : (
            <span className="chip chip-cinza">Cancelada com a venda</span>
          )}
        </section>
      ))}

      <Pagamentos extrato={extrato} nomeDa={nomeDa} aoEstornar={carregar} />

      {credito && credito.movimentos.length > 0 && <CreditoNaLoja credito={credito} nomeDa={nomeDa} />}

      <div className="ficha-rodape">
        {c.ativo ? (
          <button
            type="button"
            className="botao botao-secundario"
            onClick={mudarSituacao}
            disabled={extrato.saldoDevedor > 0}
            title={extrato.saldoDevedor > 0 ? 'Só dá para inativar quem não deve nada.' : undefined}
          >
            <UserX size={18} aria-hidden="true" />
            Inativar cliente
          </button>
        ) : (
          <button type="button" className="botao botao-secundario" onClick={mudarSituacao}>
            <UserCheck size={18} aria-hidden="true" />
            Reativar cliente
          </button>
        )}
        {c.ativo && extrato.saldoDevedor > 0 && <span className="ajuda">Só dá para inativar quem não deve nada.</span>}
      </div>
    </>
  );
}

function CompraAberta({ conta, descricao }: { conta: ContaResumo; descricao: string | null | undefined }) {
  return (
    <section className="cartao ficha-compra">
      <div className="ficha-compra-titulo">
        <div>
          <h3>
            Compra de {data(conta.dataDaCompra)} · {reais(conta.valorTotal)} em {conta.parcelas.length}x
          </h3>
          <span className="ajuda">
            {descricao ? descricao + ' · ' : ''}
            {conta.vendaId === null ? 'Da ficha em papel' : <Link to={`/vendas/${conta.vendaId}`}>Ver comprovante</Link>}
          </span>
        </div>
        <span className="chip chip-amarelo">Falta {reais(conta.saldo)}</span>
      </div>
      <div className="rolagem">
        <table className="tabela">
          <thead>
            <tr>
              <th scope="col">Parcela</th>
              <th scope="col">Vencimento</th>
              <th scope="col" className="numero">Valor</th>
              <th scope="col" className="numero">Pago</th>
              <th scope="col" className="numero">Falta</th>
              <th scope="col">Situação</th>
            </tr>
          </thead>
          <tbody>
            {conta.parcelas.map((p) => (
              <tr key={p.id}>
                <td>
                  {p.numero}/{conta.parcelas.length}
                </td>
                <td>{data(p.vencimento)}</td>
                <td className="numero">{reais(p.valor)}</td>
                <td className="numero">{reais(p.pago)}</td>
                <td className="numero">
                  <strong>{reais(p.saldo)}</strong>
                </td>
                <td>
                  <SituacaoDaParcela parcela={p} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

interface PropsPagamentos {
  extrato: ExtratoDaCliente;
  nomeDa: (id: number) => string;
  aoEstornar: () => void;
}

function Pagamentos({ extrato, nomeDa, aoEstornar }: PropsPagamentos) {
  const [estornando, setEstornando] = useState<number | null>(null);
  const [motivo, setMotivo] = useState('');
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const dataDaConta = new Map(extrato.contas.map((k) => [k.id, k]));
  const recebimentos = [...extrato.recebimentos].sort((a, b) => b.recebidoEm.localeCompare(a.recebidoEm));

  function abateu(r: RecebimentoResumo): string {
    return r.abatimentos
      .map((a) => {
        const conta = dataDaConta.get(a.contaId);
        const compra = conta ? ` da compra de ${data(conta.dataDaCompra).substring(0, 5)}` : '';
        return `${a.numeroDaParcela}/${conta?.parcelas.length ?? '?'}${compra} · ${reais(a.valor)}`;
      })
      .join('; ');
  }

  async function confirmar(id: number) {
    if (!motivo.trim()) {
      setErro('Informe o motivo do estorno.');
      return;
    }
    setEnviando(true);
    setErro(null);
    try {
      await estornarRecebimento(id, motivo.trim());
      setEstornando(null);
      setMotivo('');
      aoEstornar();
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível estornar.');
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section className="cartao ficha-pagamentos">
      <div className="cartao-titulo">
        <h2>Pagamentos</h2>
      </div>
      {recebimentos.length === 0 ? (
        <p className="ajuda ficha-vazio">Nenhum pagamento recebido ainda.</p>
      ) : (
        <div className="rolagem">
          <table className="tabela">
            <thead>
              <tr>
                <th scope="col">Data</th>
                <th scope="col" className="numero">Valor</th>
                <th scope="col">Forma</th>
                <th scope="col">Abateu</th>
                <th scope="col">Por</th>
                <th scope="col">
                  <span className="so-leitor">Ação</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {recebimentos.map((r) => {
                const estornado = r.estornadoEm !== null;
                return (
                  <tr key={r.id} className={estornado ? 'ficha-estornado' : ''}>
                    <td className="ficha-sem-quebra">{dataHora(r.recebidoEm)}</td>
                    <td className="numero">{estornado ? <s>{reais(r.valor)}</s> : <strong>{reais(r.valor)}</strong>}</td>
                    <td>{FORMA_CURTA[r.forma]}</td>
                    <td>
                      <div className="ficha-abateu">
                        {estornado ? <s>{abateu(r)}</s> : abateu(r)}
                        {estornado && (
                          <span className="chip chip-cinza">
                            <Undo2 size={12} aria-hidden="true" />
                            Estornado · {r.motivoEstorno}
                          </span>
                        )}
                        {estornando === r.id && (
                          <div className="ficha-estorno">
                            <label className="rotulo" htmlFor={'motivo-' + r.id}>
                              Motivo do estorno
                            </label>
                            <input
                              id={'motivo-' + r.id}
                              className="campo"
                              maxLength={200}
                              autoFocus
                              placeholder="Ex.: lançado em dobro"
                              value={motivo}
                              onChange={(e) => setMotivo(e.target.value)}
                              onKeyDown={(e) => e.key === 'Enter' && confirmar(r.id)}
                            />
                            <span className="ajuda">O pagamento volta a ser dívida e o valor sai do caixa de hoje.</span>
                            {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
                            <div className="ficha-estorno-botoes">
                              <button
                                type="button"
                                className="botao botao-secundario botao-pequeno"
                                onClick={() => {
                                  setEstornando(null);
                                  setErro(null);
                                }}
                              >
                                Voltar
                              </button>
                              <button type="button" className="botao botao-perigo botao-pequeno" disabled={enviando} onClick={() => confirmar(r.id)}>
                                {enviando ? 'Estornando…' : 'Confirmar estorno'}
                              </button>
                            </div>
                          </div>
                        )}
                      </div>
                    </td>
                    <td>{nomeDa(r.recebidoPor)}</td>
                    <td className="numero">
                      <div className="ficha-acoes">
                      <Link to={`/recebimentos/${r.id}`} className="botao botao-secundario botao-pequeno">
                        Recibo
                      </Link>
                      {!estornado && estornando !== r.id && (
                        <button
                          type="button"
                          className="botao botao-secundario botao-pequeno"
                          aria-label={`Estornar pagamento de ${dataHora(r.recebidoEm)}`}
                          onClick={() => {
                            setEstornando(r.id);
                            setMotivo('');
                            setErro(null);
                          }}
                        >
                          <Undo2 size={16} aria-hidden="true" />
                          Estornar
                        </button>
                      )}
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
  );
}

/** Crédito de devoluções no cadastro da cliente (RF51, RN15): o saldo e de onde veio cada valor. */
function CreditoNaLoja({ credito, nomeDa }: { credito: CreditoDaCliente; nomeDa: (id: number) => string }) {
  const movimentos = [...credito.movimentos].reverse();
  return (
    <section className="cartao ficha-pagamentos" aria-labelledby="ficha-credito-titulo">
      <div className="cartao-titulo ficha-credito-titulo">
        <h2 id="ficha-credito-titulo">
          <Ticket size={18} aria-hidden="true" />
          Crédito na loja
        </h2>
        <span className={'ficha-credito-saldo' + (credito.saldo > 0 ? ' ficha-verde' : '')}>
          {credito.saldo > 0 ? `${reais(credito.saldo)} para usar` : 'Sem crédito agora'}
        </span>
      </div>
      <p className="ajuda ficha-credito-ajuda">O crédito não vence. Dá para usar em compras (na tela de venda) ou para pagar parcelas.</p>
      <div className="rolagem">
        <table className="tabela">
          <thead>
            <tr>
              <th scope="col">Data</th>
              <th scope="col">O que foi</th>
              <th scope="col" className="numero">Valor</th>
              <th scope="col">Por</th>
            </tr>
          </thead>
          <tbody>
            {movimentos.map((m) => (
              <tr key={m.id}>
                <td className="ficha-sem-quebra">{dataHora(m.em)}</td>
                <td>
                  {m.descricao}
                  {m.vendaId !== null && (
                    <>
                      {' · '}
                      <Link to={`/vendas/${m.vendaId}`}>ver venda</Link>
                    </>
                  )}
                  {m.recebimentoId !== null && (
                    <>
                      {' · '}
                      <Link to={`/recebimentos/${m.recebimentoId}`}>ver recibo</Link>
                    </>
                  )}
                </td>
                <td className={'numero' + (m.valor > 0 ? ' ficha-verde' : '')}>{reaisComSinal(m.valor)}</td>
                <td>{nomeDa(m.registradoPor)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
