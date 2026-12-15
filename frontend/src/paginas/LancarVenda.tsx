import {
  Banknote,
  Check,
  CircleAlert,
  CircleCheck,
  CreditCard,
  HandCoins,
  Landmark,
  Plus,
  QrCode,
  Ticket,
  User,
  X,
  type LucideIcon,
} from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';

import { caixaAtual, NOME_DA_FORMA, type FormaDePagamento, type SessaoDeCaixa } from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import type { ClienteResumo } from '../api/clientes';
import { creditoDaCliente, extratoDaCliente, obterFamilia, simularCrediario, type ParcelaSimulada } from '../api/crediario';
import { registrarVenda, vendasDeHoje, type NovaVenda, type VendasDoDia } from '../api/vendas';
import { BuscaDeCliente } from '../componentes/BuscaDeCliente';
import { Cabecalho } from '../componentes/Cabecalho';
import { FormularioDeCliente } from '../componentes/FormularioDeCliente';
import { CampoDinheiro } from '../componentes/CampoDinheiro';
import { ErroDoCampo, MensagemDeAviso, MensagemDeErro } from '../componentes/Mensagens';
import { centavos, data, hora, lerValor, numeroBr, reais, telefone } from '../util/formato';
import './LancarVenda.css';

const FORMAS: FormaDePagamento[] = ['DINHEIRO', 'DEBITO', 'CREDITO', 'PIX_MAQUINETA', 'PIX_CNPJ', 'CREDIARIO', 'CREDITO_DA_CLIENTE'];

const ICONE_DA_FORMA: Record<FormaDePagamento, LucideIcon> = {
  DINHEIRO: Banknote,
  DEBITO: CreditCard,
  CREDITO: CreditCard,
  PIX_MAQUINETA: QrCode,
  PIX_CNPJ: Landmark,
  CREDIARIO: HandCoins,
  CREDITO_DA_CLIENTE: Ticket,
};

/** Nome curto, para o select e a lista de vendas. */
const FORMA_CURTA: Record<FormaDePagamento, string> = { ...NOME_DA_FORMA, CREDIARIO: 'Crediário' };

interface LinhaDePagamento {
  chave: number;
  forma: FormaDePagamento;
  valor: string;
  vezes: string;
}

interface InfoDaCliente {
  saldoDevedor: number;
  totalVencido: number;
  familia: string | null;
  /** Crédito na loja, de devoluções. */
  credito: number;
}

let proximaChave = 1;
const novaLinha = (forma: FormaDePagamento, valor = ''): LinhaDePagamento => ({ chave: proximaChave++, forma, valor, vezes: '' });

/** Lançamento de venda sem itens (RF10–RF18): valor, formas de pagamento, troco e crediário. */
export function LancarVenda() {
  const navegar = useNavigate();
  const [caixa, setCaixa] = useState<SessaoDeCaixa | null | undefined>(undefined);
  const [doDia, setDoDia] = useState<VendasDoDia | null>(null);

  const [total, setTotal] = useState('');
  const [descricao, setDescricao] = useState('');
  const [cliente, setCliente] = useState<ClienteResumo | null>(null);
  const [infoCliente, setInfoCliente] = useState<InfoDaCliente | null>(null);
  /** Nome digitado quando a usuária escolhe "Cadastrar nova cliente"; null fora do cadastro. */
  const [novaCliente, setNovaCliente] = useState<string | null>(null);
  const [linhas, setLinhas] = useState<LinhaDePagamento[]>([novaLinha('DINHEIRO')]);
  const [recebido, setRecebido] = useState('');
  const [parcelas, setParcelas] = useState(1);
  const [vencimento, setVencimento] = useState('');
  const [simulacao, setSimulacao] = useState<ParcelaSimulada[]>([]);

  const [tentou, setTentou] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);
  const campoTotal = useRef<HTMLInputElement>(null);

  useEffect(() => {
    caixaAtual().then(setCaixa).catch(() => setCaixa(null));
    vendasDeHoje().then(setDoDia).catch(() => {});
  }, []);

  useEffect(() => {
    setInfoCliente(null);
    if (!cliente) return;
    let atual = true;
    extratoDaCliente(cliente.id)
      .then(async (extrato) => {
        const familia = cliente.familiaId ? (await obterFamilia(cliente.familiaId).catch(() => null))?.nome ?? null : null;
        const credito = (await creditoDaCliente(cliente.id).catch(() => null))?.saldo ?? 0;
        if (atual) setInfoCliente({ saldoDevedor: extrato.saldoDevedor, totalVencido: extrato.totalVencido, familia, credito });
      })
      .catch(() => {});
    return () => {
      atual = false;
    };
  }, [cliente]);

  const valorTotal = lerValor(total);
  const valores = linhas.map((l) => lerValor(l.valor));
  const soma = valores.reduce<number>((s, v) => s + (v ?? 0), 0);
  const falta = valorTotal === null ? null : (centavos(valorTotal) - centavos(soma)) / 100;
  const linhaDinheiro = linhas.find((l) => l.forma === 'DINHEIRO');
  const valorDinheiro = linhaDinheiro ? lerValor(linhaDinheiro.valor) : null;
  const valorRecebido = lerValor(recebido);
  const troco =
    valorDinheiro !== null && valorRecebido !== null ? (centavos(valorRecebido) - centavos(valorDinheiro)) / 100 : null;
  const linhaCrediario = linhas.find((l) => l.forma === 'CREDIARIO');
  const creditoDisponivel = cliente && infoCliente ? infoCliente.credito : 0;
  /** "Crédito da cliente" só aparece quando a cliente escolhida tem crédito (ou a linha já existe). */
  const formasDisponiveis = FORMAS.filter((f) => f !== 'CREDITO_DA_CLIENTE' || creditoDisponivel > 0 || linhas.some((l) => l.forma === f));
  const linhaCredito = linhas.find((l) => l.forma === 'CREDITO_DA_CLIENTE');
  const valorCredito = linhaCredito ? lerValor(linhaCredito.valor) : null;
  const valorCrediario = linhaCrediario ? lerValor(linhaCrediario.valor) : null;

  useEffect(() => {
    if (!valorCrediario || valorCrediario <= 0) {
      setSimulacao([]);
      return;
    }
    const espera = setTimeout(() => {
      simularCrediario(valorCrediario, parcelas, vencimento || undefined)
        .then(setSimulacao)
        .catch(() => setSimulacao([]));
    }, 200);
    return () => clearTimeout(espera);
  }, [valorCrediario, parcelas, vencimento]);

  /** Com uma forma só, o valor dela acompanha o total. */
  function mudarTotal(texto: string) {
    setTotal(texto);
    if (linhas.length === 1) {
      const n = lerValor(texto);
      setLinhas([{ ...linhas[0], valor: n === null ? '' : numeroBr(n) }]);
    }
  }

  /** Com duas formas, mudar o valor de uma completa a outra com o que falta para o total. */
  function mudarLinha(chave: number, mudanca: Partial<LinhaDePagamento>) {
    let novas = linhas.map((l) => (l.chave === chave ? { ...l, ...mudanca } : l));
    if (mudanca.valor !== undefined && novas.length === 2 && valorTotal !== null) {
      const digitado = lerValor(mudanca.valor);
      const resto = digitado === null ? null : (centavos(valorTotal) - centavos(digitado)) / 100;
      if (resto !== null && resto > 0) {
        novas = novas.map((l) => (l.chave === chave ? l : { ...l, valor: numeroBr(resto) }));
      }
    }
    setLinhas(novas);
  }

  function adicionarForma() {
    const livre = formasDisponiveis.find((f) => f !== 'CREDITO_DA_CLIENTE' && !linhas.some((l) => l.forma === f));
    if (!livre) return;
    const resto = falta !== null && falta > 0 ? numeroBr(falta) : '';
    setLinhas([...linhas, novaLinha(livre, resto)]);
  }

  /**
   * Usa o crédito da cliente na venda, até o valor da venda. Com uma forma só, a outra fica com o resto;
   * com várias, o crédito cobre o que ainda falta.
   */
  function usarCredito() {
    if (linhaCredito || creditoDisponivel <= 0) return;
    if (valorTotal === null) {
      setLinhas([...linhas, novaLinha('CREDITO_DA_CLIENTE', numeroBr(creditoDisponivel))]);
      return;
    }
    if (linhas.length === 1) {
      const comCredito = Math.min(creditoDisponivel, valorTotal);
      const resto = (centavos(valorTotal) - centavos(comCredito)) / 100;
      const credito = novaLinha('CREDITO_DA_CLIENTE', numeroBr(comCredito));
      setLinhas(resto > 0 ? [{ ...linhas[0], valor: numeroBr(resto) }, credito] : [credito]);
      return;
    }
    const faltando = falta !== null && falta > 0 ? falta : 0;
    setLinhas([...linhas, novaLinha('CREDITO_DA_CLIENTE', faltando > 0 ? numeroBr(Math.min(creditoDisponivel, faltando)) : '')]);
  }

  function removerLinha(chave: number) {
    const restantes = linhas.filter((l) => l.chave !== chave);
    if (restantes.length === 1 && valorTotal !== null) {
      restantes[0] = { ...restantes[0], valor: numeroBr(valorTotal) };
    }
    setLinhas(restantes);
  }

  function limpar() {
    setTotal('');
    setDescricao('');
    setCliente(null);
    setNovaCliente(null);
    setLinhas([novaLinha('DINHEIRO')]);
    setRecebido('');
    setParcelas(1);
    setVencimento('');
    setTentou(false);
    setErro(null);
    campoTotal.current?.focus();
  }

  function conferir(): Record<string, string> {
    const e: Record<string, string> = {};
    if (valorTotal === null || valorTotal <= 0) e.total = 'Informe o valor da venda.';
    linhas.forEach((l, i) => {
      if (valores[i] === null || valores[i]! <= 0) e['pagamento-' + l.chave] = 'Informe o valor.';
    });
    if (Object.keys(e).length === 0 && falta !== 0) {
      e.pagamentos = falta! > 0 ? `Ainda faltam ${reais(falta!)} para fechar o total.` : `As formas passam ${reais(-falta!)} do total.`;
    }
    if (linhaCrediario && !cliente) e.cliente = 'Venda no crediário precisa de uma cliente cadastrada.';
    if (linhaCredito && !cliente) e.cliente = 'Para pagar com crédito, escolha a cliente.';
    if (linhaCredito && cliente && valorCredito !== null && centavos(valorCredito) > centavos(creditoDisponivel)) {
      e['pagamento-' + linhaCredito.chave] = creditoDisponivel > 0 ? `A cliente tem só ${reais(creditoDisponivel)} de crédito.` : 'Esta cliente não tem crédito.';
    }
    if (recebido.trim() && valorRecebido === null) e.recebido = 'Valor inválido.';
    if (troco !== null && troco < 0) e.recebido = 'O dinheiro recebido é menor que o valor em dinheiro.';
    return e;
  }

  async function registrar(evento: FormEvent) {
    evento.preventDefault();
    setTentou(true);
    setErro(null);
    if (Object.keys(conferir()).length > 0) return;

    const venda: NovaVenda = {
      valorTotal: valorTotal!,
      descricao: descricao.trim() || undefined,
      pagamentos: linhas.map((l, i) => ({
        forma: l.forma,
        valor: valores[i]!,
        parcelasNoCartao: l.forma === 'CREDITO' && l.vezes ? Number(l.vezes) : undefined,
      })),
      dinheiroRecebido: linhaDinheiro && valorRecebido !== null ? valorRecebido : undefined,
      clienteId: cliente?.id,
      crediario: linhaCrediario ? { parcelas, primeiroVencimento: vencimento || undefined } : undefined,
    };
    setEnviando(true);
    try {
      const registrada = await registrarVenda(venda);
      navegar(`/vendas/${registrada.id}`);
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível registrar a venda.');
      setEnviando(false);
    }
  }

  // Depois da primeira tentativa, os erros acompanham o que a usuária corrige.
  const erros = tentou ? conferir() : {};
  const caixaFechado = caixa === null;
  return (
    <>
      <Cabecalho
        titulo="Lançar venda"
        subtitulo="Valor e forma de pagamento · os itens continuam no sistema da nota fiscal"
        acoes={
          caixa ? (
            <span className="chip chip-verde">
              <CircleCheck size={14} aria-hidden="true" />
              Caixa aberto desde {hora(caixa.abertaEm)}
            </span>
          ) : undefined
        }
      />
      {caixaFechado && (
        <MensagemDeAviso>
          O caixa está fechado. <Link to="/caixa">Abra o caixa</Link> para lançar vendas.
        </MensagemDeAviso>
      )}
      <div className="venda">
        <form className="venda-form" onSubmit={registrar} noValidate>
          <section className="cartao venda-dados">
            <div className="campo-grupo">
              <label className="rotulo" htmlFor="total">
                Valor total
              </label>
              <CampoDinheiro
                id="total"
                valor={total}
                aoMudar={mudarTotal}
                erro={erros.total}
                grande
                autoFocus
                campoRef={campoTotal}
              />
              <ErroDoCampo id="total" erro={erros.total} />
            </div>
            <div className="campo-grupo">
              <label className="rotulo" htmlFor="descricao">
                O que levou <span className="opcional">(opcional)</span>
              </label>
              <input
                id="descricao"
                className="campo venda-descricao"
                maxLength={200}
                placeholder="Ex.: 2 blusas e 1 sandália"
                value={descricao}
                onChange={(e) => setDescricao(e.target.value)}
              />
            </div>
            <div className="campo-grupo venda-cliente">
              <label className="rotulo" htmlFor="cliente">
                Cliente <span className="opcional">(obrigatória no crediário)</span>
              </label>
              {cliente ? (
                <div className="venda-cliente-escolhida">
                  <User size={18} aria-hidden="true" />
                  <div>
                    <strong>{cliente.nome}</strong>
                    <span className="ajuda">
                      {[
                        telefone(cliente.telefone),
                        infoCliente && (infoCliente.saldoDevedor > 0 ? `deve ${reais(infoCliente.saldoDevedor)}` : 'nada em aberto'),
                        infoCliente?.familia,
                      ]
                        .filter(Boolean)
                        .join(' · ')}
                    </span>
                    {infoCliente && infoCliente.totalVencido > 0 && (
                      <span className="venda-cliente-vencido">
                        <CircleAlert size={14} aria-hidden="true" />
                        {reais(infoCliente.totalVencido)} vencido
                      </span>
                    )}
                    {infoCliente && infoCliente.credito > 0 && (
                      <span className="venda-cliente-credito">
                        <Ticket size={14} aria-hidden="true" />
                        Tem {reais(infoCliente.credito)} de crédito na loja
                        {!linhaCredito && (
                          <button type="button" className="venda-usar-credito" onClick={usarCredito}>
                            Usar na venda
                          </button>
                        )}
                      </span>
                    )}
                  </div>
                  <button type="button" className="botao botao-secundario botao-pequeno" onClick={() => setCliente(null)}>
                    Trocar
                  </button>
                </div>
              ) : novaCliente !== null ? (
                <div className="venda-nova-cliente">
                  <FormularioDeCliente
                    nomeInicial={novaCliente}
                    aoCancelar={() => setNovaCliente(null)}
                    aoSalvar={(c) => {
                      setNovaCliente(null);
                      setCliente(c);
                    }}
                  />
                </div>
              ) : (
                <BuscaDeCliente id="cliente" aoEscolher={setCliente} aoCadastrar={setNovaCliente} />
              )}
              <ErroDoCampo id="cliente" erro={erros.cliente} />
            </div>
          </section>

          <section className="cartao venda-pagamento">
            <div className="venda-pagamento-titulo">
              <h2>Pagamento</h2>
              <StatusDaSoma falta={falta} soma={soma} />
            </div>
            {linhas.map((l) => {
              const Icone = ICONE_DA_FORMA[l.forma];
              const idValor = 'pagamento-' + l.chave;
              return (
                <div key={l.chave} className="venda-linha-grupo">
                  <div className="venda-linha">
                    <div className="venda-forma">
                      <Icone size={18} aria-hidden="true" />
                      <select
                        className="campo"
                        aria-label="Forma de pagamento"
                        value={l.forma}
                        onChange={(e) => mudarLinha(l.chave, { forma: e.target.value as FormaDePagamento, vezes: '' })}
                      >
                        {formasDisponiveis.filter((f) => f === l.forma || !linhas.some((o) => o.forma === f)).map((f) => (
                          <option key={f} value={f}>
                            {FORMA_CURTA[f]}
                          </option>
                        ))}
                      </select>
                    </div>
                    <div>
                      <CampoDinheiro
                        id={idValor}
                        rotuloAcessivel={'Valor em ' + FORMA_CURTA[l.forma].toLowerCase()}
                        valor={l.valor}
                        aoMudar={(texto) => mudarLinha(l.chave, { valor: texto })}
                        erro={erros[idValor]}
                      />
                      <ErroDoCampo id={idValor} erro={erros[idValor]} />
                    </div>
                    <button
                      type="button"
                      className="venda-remover"
                      aria-label={'Remover ' + FORMA_CURTA[l.forma].toLowerCase()}
                      disabled={linhas.length === 1}
                      onClick={() => removerLinha(l.chave)}
                    >
                      <X size={18} aria-hidden="true" />
                    </button>
                  </div>
                  {l.forma === 'CREDITO' && (
                    <div className="venda-sublinha">
                      <label className="rotulo" htmlFor={'vezes-' + l.chave}>
                        Vezes na maquineta <span className="opcional">(opcional)</span>
                      </label>
                      <select
                        id={'vezes-' + l.chave}
                        className="campo"
                        value={l.vezes}
                        onChange={(e) => mudarLinha(l.chave, { vezes: e.target.value })}
                      >
                        <option value="">—</option>
                        {Array.from({ length: 12 }, (_, i) => i + 1).map((n) => (
                          <option key={n} value={n}>
                            {n === 1 ? 'À vista' : n + 'x'}
                          </option>
                        ))}
                      </select>
                      <span />
                    </div>
                  )}
                  {l.forma === 'DINHEIRO' && (
                    <>
                      <div className="venda-sublinha">
                        <label className="rotulo" htmlFor="recebido">
                          Dinheiro recebido <span className="opcional">(para o troco)</span>
                        </label>
                        <div>
                          <CampoDinheiro id="recebido" valor={recebido} aoMudar={setRecebido} erro={erros.recebido} />
                          <ErroDoCampo id="recebido" erro={erros.recebido} />
                        </div>
                        <span />
                      </div>
                      {troco !== null && troco > 0 && (
                        <div className="venda-troco" role="status">
                          <span>Troco</span>
                          <strong>{reais(troco)}</strong>
                        </div>
                      )}
                    </>
                  )}
                </div>
              );
            })}
            {formasDisponiveis.some((f) => f !== 'CREDITO_DA_CLIENTE' && !linhas.some((l) => l.forma === f)) && (
              <button type="button" className="venda-adicionar" onClick={adicionarForma}>
                <Plus size={16} aria-hidden="true" />
                Adicionar forma de pagamento
              </button>
            )}
            {erros.pagamentos && <MensagemDeErro>{erros.pagamentos}</MensagemDeErro>}
          </section>

          {linhaCrediario && (
            <section className="cartao venda-crediario">
              <h2>Crediário{valorCrediario ? ' · ' + reais(valorCrediario) : ''}</h2>
              <div className="venda-crediario-campos">
                <div className="campo-grupo">
                  <span className="rotulo" id="parcelas-rotulo">
                    Parcelas
                  </span>
                  <div className="segmentado" role="group" aria-labelledby="parcelas-rotulo">
                    {[1, 2, 3, 4].map((n) => (
                      <button key={n} type="button" aria-pressed={parcelas === n} onClick={() => setParcelas(n)}>
                        {n}x
                      </button>
                    ))}
                  </div>
                </div>
                <div className="campo-grupo venda-vencimento">
                  <label className="rotulo" htmlFor="vencimento">
                    Primeiro vencimento
                  </label>
                  <input
                    id="vencimento"
                    type="date"
                    className="campo"
                    value={vencimento || simulacao[0]?.vencimento || ''}
                    onChange={(e) => setVencimento(e.target.value)}
                  />
                </div>
                <p className="ajuda">As outras vencem no mesmo dia dos meses seguintes.</p>
              </div>
              {simulacao.length > 0 && (
                <div className="venda-parcelas">
                  <table className="tabela">
                    <thead>
                      <tr>
                        <th scope="col">Parcela</th>
                        <th scope="col">Vencimento</th>
                        <th scope="col" className="numero">
                          Valor
                        </th>
                      </tr>
                    </thead>
                    <tbody>
                      {simulacao.map((p) => (
                        <tr key={p.numero}>
                          <td>
                            {p.numero}/{simulacao.length}
                          </td>
                          <td>{data(p.vencimento)}</td>
                          <td className="numero">{reais(p.valor)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          )}

          {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
          <div className="venda-botoes">
            <button type="button" className="botao botao-secundario" onClick={limpar}>
              Limpar
            </button>
            <button type="submit" className="botao" disabled={enviando || caixaFechado}>
              <Check size={18} aria-hidden="true" />
              {enviando ? 'Registrando…' : 'Registrar venda'}
            </button>
          </div>
        </form>

        <VendasDeHoje doDia={doDia} />
      </div>
    </>
  );
}

function StatusDaSoma({ falta, soma }: { falta: number | null; soma: number }) {
  if (falta === null || soma === 0) return null;
  if (falta === 0) {
    return (
      <span className="venda-status venda-status-ok">
        <CircleCheck size={16} aria-hidden="true" />
        Soma {reais(soma)} confere com o total
      </span>
    );
  }
  return (
    <span className="venda-status venda-status-erro">
      <CircleAlert size={16} aria-hidden="true" />
      {falta > 0 ? `Faltam ${reais(falta)}` : `Passou ${reais(-falta)} do total`}
    </span>
  );
}

function VendasDeHoje({ doDia }: { doDia: VendasDoDia | null }) {
  return (
    <section className="cartao venda-hoje">
      <div className="venda-hoje-titulo">
        <h2>Vendas de hoje</h2>
        {doDia && (
          <span className="ajuda">
            {doDia.quantidade} {doDia.quantidade === 1 ? 'venda' : 'vendas'} · {reais(doDia.totalVendido)} · canceladas não contam
          </span>
        )}
      </div>
      {doDia && doDia.vendas.length === 0 && <p className="ajuda venda-hoje-vazio">Nenhuma venda hoje ainda.</p>}
      <ul>
        {doDia?.vendas.map((v) => {
          const cancelada = v.situacao === 'CANCELADA';
          const formas = v.pagamentos
            .map((p) => FORMA_CURTA[p.forma] + (p.parcelasNoCartao && p.parcelasNoCartao > 1 ? ` ${p.parcelasNoCartao}x` : ''))
            .join(' + ');
          return (
            <li key={v.id}>
              <Link to={`/vendas/${v.id}`} className="venda-hoje-item">
                <div>
                  <span className={'venda-hoje-desc' + (cancelada ? ' venda-cancelada' : '')}>
                    {v.descricao || `Venda nº ${v.id}`}
                  </span>
                  <span className="ajuda">
                    {hora(v.registradaEm)} · {formas}
                  </span>
                </div>
                <div className="venda-hoje-valor">
                  <span className={cancelada ? 'venda-cancelada' : ''}>{reais(v.valorTotal)}</span>
                  {cancelada && <span className="chip chip-cinza">Cancelada</span>}
                </div>
              </Link>
            </li>
          );
        })}
      </ul>
      <div className="venda-hoje-rodape">
        <Link to="/caixa">Ver o caixa</Link>
      </div>
    </section>
  );
}
