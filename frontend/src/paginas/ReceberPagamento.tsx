import { Banknote, Check, CreditCard, QrCode, Smartphone, Ticket, type LucideIcon } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router';

import { caixaAtual, NOME_DA_FORMA, type FormaDePagamento } from '../api/caixa';
import { ErroDaApi } from '../api/cliente';
import { creditoDaCliente, extratoDaCliente, receberPagamento, type ContaResumo, type ExtratoDaCliente, type ParcelaResumo } from '../api/crediario';
import { obterVenda } from '../api/vendas';
import { Cabecalho } from '../componentes/Cabecalho';
import { CampoDinheiro } from '../componentes/CampoDinheiro';
import { ErroDoCampo, MensagemDeAviso, MensagemDeErro } from '../componentes/Mensagens';
import { SituacaoDaParcela } from '../componentes/SituacaoDaParcela';
import { centavos, data, lerValor, numeroBr, reais } from '../util/formato';
import './ReceberPagamento.css';

const FORMAS: { forma: FormaDePagamento; icone: LucideIcon }[] = [
  { forma: 'DINHEIRO', icone: Banknote },
  { forma: 'DEBITO', icone: CreditCard },
  { forma: 'CREDITO', icone: CreditCard },
  { forma: 'PIX_MAQUINETA', icone: Smartphone },
  { forma: 'PIX_CNPJ', icone: QrCode },
];

interface ParcelaEmAberto {
  parcela: ParcelaResumo;
  conta: ContaResumo;
}

/** Mesma ordem do backend: vencimento, data da compra, compra e número da parcela (RN06). */
function emAberto(extrato: ExtratoDaCliente, contaId: number | null): ParcelaEmAberto[] {
  return extrato.contas
    .filter((c) => c.situacao === 'ABERTA' && (contaId === null || c.id === contaId))
    .flatMap((conta) => conta.parcelas.filter((p) => p.saldo > 0).map((parcela) => ({ parcela, conta })))
    .sort(
      (a, b) =>
        a.parcela.vencimento.localeCompare(b.parcela.vencimento) ||
        a.conta.dataDaCompra.localeCompare(b.conta.dataDaCompra) ||
        a.conta.criadaEm.localeCompare(b.conta.criadaEm) ||
        a.conta.id - b.conta.id ||
        a.parcela.numero - b.parcela.numero,
    );
}

const somar = (lista: ParcelaEmAberto[]) => lista.reduce((s, p) => s + centavos(p.parcela.saldo), 0) / 100;

/** Recebimento de crediário (RF19, RF20): valor, forma, troco e a prévia de quais parcelas vão ser abatidas. */
export function ReceberPagamento() {
  const clienteId = Number(useParams().id);
  const navegar = useNavigate();
  const [extrato, setExtrato] = useState<ExtratoDaCliente | null>(null);
  const [caixaAberto, setCaixaAberto] = useState(true);
  const [descricoes, setDescricoes] = useState<Record<number, string | null>>({});
  const [credito, setCredito] = useState(0);

  const [valor, setValor] = useState('');
  const [escolherCompra, setEscolherCompra] = useState(false);
  const [contaId, setContaId] = useState<number | null>(null);
  const [forma, setForma] = useState<FormaDePagamento>('DINHEIRO');
  const [recebido, setRecebido] = useState('');
  const [observacao, setObservacao] = useState('');
  const [tentou, setTentou] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  useEffect(() => {
    extratoDaCliente(clienteId)
      .then((e) => {
        setExtrato(e);
        const abertas = e.contas.filter((c) => c.situacao === 'ABERTA');
        // Compra do papel já traz a descrição; a da venda fica na venda.
        Promise.all(
          abertas.map((c) =>
            c.vendaId === null
              ? Promise.resolve([c.id, c.descricao] as const)
              : obterVenda(c.vendaId).then((v) => [c.id, v.descricao] as const).catch(() => [c.id, null] as const),
          ),
        ).then(
          (pares) => setDescricoes(Object.fromEntries(pares)),
        );
      })
      .catch((e) => setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar a cliente.'));
    caixaAtual()
      .then((c) => setCaixaAberto(c !== null))
      .catch(() => {});
    creditoDaCliente(clienteId)
      .then((c) => setCredito(c.saldo))
      .catch(() => {});
  }, [clienteId]);

  const voltar = { para: `/clientes/${clienteId}`, texto: 'Ficha da cliente' };
  if (!extrato) {
    return (
      <>
        <Cabecalho titulo="Receber pagamento" voltar={voltar} subtitulo={erro ? undefined : 'Carregando…'} />
        {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      </>
    );
  }

  const contasAbertas = extrato.contas.filter((c) => c.situacao === 'ABERTA');
  const compra = escolherCompra ? contaId : null;
  const parcelas = emAberto(extrato, compra);
  const maximo = somar(parcelas);
  const vencidas = parcelas.filter((p) => p.parcela.situacao === 'VENCIDA' || p.parcela.situacao === 'VENCE_HOJE');
  const valorPago = lerValor(valor);
  const valorRecebido = lerValor(recebido);
  const troco = forma === 'DINHEIRO' && valorPago !== null && valorRecebido !== null ? (centavos(valorRecebido) - centavos(valorPago)) / 100 : null;

  // Prévia do abatimento: da parcela mais antiga para a mais nova.
  let restante = valorPago === null ? 0 : centavos(valorPago);
  const previa = parcelas.map((p) => {
    const abate = Math.min(restante, centavos(p.parcela.saldo));
    restante -= abate;
    return { ...p, abate: abate / 100, fica: (centavos(p.parcela.saldo) - abate) / 100 };
  });
  const ficaDevendo = valorPago === null ? extrato.saldoDevedor : (centavos(extrato.saldoDevedor) - centavos(Math.min(valorPago, maximo))) / 100;

  const erros: Record<string, string> = {};
  if (tentou) {
    if (escolherCompra && contaId === null) erros.compra = 'Escolha a compra que ela está pagando.';
    if (valorPago === null || valorPago <= 0) erros.valor = 'Informe o valor.';
    else if (centavos(valorPago) > centavos(maximo))
      erros.valor = escolherCompra ? `Nesta compra faltam só ${reais(maximo)}.` : `Ela deve ${reais(maximo)} no total.`;
    if (forma === 'CREDITO_DA_CLIENTE' && valorPago !== null && centavos(valorPago) > centavos(credito))
      erros.valor = `O crédito da cliente é de ${reais(credito)}.`;
    if (recebido.trim() && valorRecebido === null) erros.recebido = 'Valor inválido.';
    else if (troco !== null && troco < 0) erros.recebido = 'O dinheiro recebido é menor que o valor pago.';
  }

  async function confirmar(evento: FormEvent) {
    evento.preventDefault();
    setTentou(true);
    setErro(null);
    const valido =
      valorPago !== null && valorPago > 0 && centavos(valorPago) <= centavos(maximo) &&
      !(forma === 'CREDITO_DA_CLIENTE' && centavos(valorPago) > centavos(credito)) && !(escolherCompra && contaId === null) && !(troco !== null && troco < 0) && !(recebido.trim() && valorRecebido === null);
    if (!valido) return;
    setEnviando(true);
    try {
      const feito = await receberPagamento(clienteId, {
        valor: valorPago!,
        forma,
        dinheiroRecebido: forma === 'DINHEIRO' && valorRecebido !== null ? valorRecebido : undefined,
        observacao: observacao.trim() || undefined,
        contaId: compra ?? undefined,
      });
      navegar(`/recebimentos/${feito.id}`, { replace: true });
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível registrar o pagamento.');
      setEnviando(false);
    }
  }

  const atalho = (nome: string, quanto: number) => (
    <button key={nome} type="button" className="botao botao-secundario botao-pequeno" onClick={() => setValor(numeroBr(quanto))}>
      {nome} · {reais(quanto)}
    </button>
  );
  const proxima = parcelas.find((p) => p.parcela.situacao === 'A_VENCER');

  return (
    <>
      <Cabecalho
        titulo="Receber pagamento"
        subtitulo={`${extrato.cliente.nome} · deve ${reais(extrato.saldoDevedor)}${
          extrato.totalVencido > 0 ? `, dos quais ${reais(extrato.totalVencido)} vencidos` : ''
        }`}
        voltar={voltar}
      />
      {!caixaAberto && (
        <MensagemDeAviso>
          O caixa está fechado. <Link to="/caixa">Abra o caixa</Link> para receber pagamentos.
        </MensagemDeAviso>
      )}
      {extrato.saldoDevedor === 0 ? (
        <MensagemDeAviso>Esta cliente não deve nada no crediário.</MensagemDeAviso>
      ) : (
        <div className="receber">
          <form className="receber-form" onSubmit={confirmar} noValidate>
            <section className="cartao receber-campos">
              <div className="campo-grupo">
                <span className="rotulo" id="abater-rotulo">
                  Abater de
                </span>
                <div className="segmentado" role="group" aria-labelledby="abater-rotulo">
                  <button type="button" aria-pressed={!escolherCompra} onClick={() => setEscolherCompra(false)}>
                    Parcela que vence primeiro
                  </button>
                  <button
                    type="button"
                    aria-pressed={escolherCompra}
                    onClick={() => {
                      setEscolherCompra(true);
                      if (contasAbertas.length === 1) setContaId(contasAbertas[0].id);
                    }}
                  >
                    Escolher a compra
                  </button>
                </div>
                {escolherCompra && (
                  <div className="receber-compras" role="radiogroup" aria-label="Compra que ela está pagando">
                    {contasAbertas.map((c) => (
                      <button
                        key={c.id}
                        type="button"
                        role="radio"
                        aria-checked={contaId === c.id}
                        className="receber-compra"
                        onClick={() => setContaId(c.id)}
                      >
                        <span className="receber-compra-titulo">
                          Compra de {data(c.dataDaCompra)} · {reais(c.valorTotal)} em {c.parcelas.length}x
                        </span>
                        <span className="ajuda">
                          {descricoes[c.id] ? descricoes[c.id] + ' · ' : ''}falta {reais(c.saldo)}
                        </span>
                      </button>
                    ))}
                  </div>
                )}
                <ErroDoCampo id="compra" erro={erros.compra} />
              </div>

              <div className="campo-grupo">
                <label className="rotulo" htmlFor="valor">
                  Valor que a cliente está pagando
                </label>
                <CampoDinheiro id="valor" valor={valor} aoMudar={setValor} erro={erros.valor} grande autoFocus />
                <ErroDoCampo id="valor" erro={erros.valor} />
              </div>
              {maximo > 0 && (
                <div className="receber-atalhos">
                  {vencidas.length > 0 && atalho('Só o vencido', somar(vencidas))}
                  {proxima && atalho(`Próxima parcela (${data(proxima.parcela.vencimento).substring(0, 5)})`, proxima.parcela.saldo)}
                  {atalho(escolherCompra ? 'Quitar a compra' : 'Tudo', maximo)}
                </div>
              )}

              <div className="campo-grupo">
                <span className="rotulo" id="forma-rotulo">
                  Forma de pagamento
                </span>
                <div role="radiogroup" aria-labelledby="forma-rotulo">
                <div className="receber-formas">
                  {FORMAS.map(({ forma: f, icone: Icone }) => (
                    <button key={f} type="button" role="radio" aria-checked={forma === f} onClick={() => setForma(f)}>
                      <Icone size={20} aria-hidden="true" />
                      {NOME_DA_FORMA[f]}
                    </button>
                  ))}
                </div>
                {credito > 0 && (
                  <button
                    type="button"
                    role="radio"
                    aria-checked={forma === 'CREDITO_DA_CLIENTE'}
                    className="receber-credito"
                    onClick={() => {
                      setForma('CREDITO_DA_CLIENTE');
                      if (!valor) setValor(numeroBr(Math.min(credito, maximo)));
                    }}
                  >
                    <Ticket size={20} aria-hidden="true" />
                    <span>
                      <strong>Crédito da cliente</strong>
                      <span className="ajuda">Ela tem {reais(credito)} de crédito na loja (de devolução)</span>
                    </span>
                  </button>
                )}
                </div>
              </div>

              {forma === 'DINHEIRO' && (
                <div className="receber-dinheiro">
                  <div className="campo-grupo">
                    <label className="rotulo" htmlFor="recebido">
                      Dinheiro recebido <span className="opcional">(para o troco)</span>
                    </label>
                    <CampoDinheiro id="recebido" valor={recebido} aoMudar={setRecebido} erro={erros.recebido} />
                    <ErroDoCampo id="recebido" erro={erros.recebido} />
                  </div>
                  {troco !== null && troco > 0 && (
                    <div className="receber-troco" role="status">
                      <span>Troco</span>
                      <strong>{reais(troco)}</strong>
                    </div>
                  )}
                </div>
              )}

              <div className="campo-grupo">
                <label className="rotulo" htmlFor="observacao">
                  Observação <span className="opcional">(opcional)</span>
                </label>
                <input
                  id="observacao"
                  className="campo"
                  maxLength={200}
                  placeholder="Ex.: pagou pela filha"
                  value={observacao}
                  onChange={(e) => setObservacao(e.target.value)}
                />
              </div>
            </section>
            {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
            <div className="receber-botoes">
              <Link to={`/clientes/${clienteId}`} className="botao botao-secundario">
                Cancelar
              </Link>
              <button type="submit" className="botao" disabled={enviando || !caixaAberto}>
                <Check size={18} aria-hidden="true" />
                {enviando ? 'Registrando…' : 'Confirmar pagamento'}
              </button>
            </div>
          </form>

          <section className="cartao receber-previa">
            <div className="cartao-titulo">
              <h2>{valorPago ? `Como os ${reais(Math.min(valorPago, maximo))} vão abater` : 'Parcelas em aberto'}</h2>
              <span className="ajuda">
                {escolherCompra
                  ? contaId === null
                    ? 'Escolha a compra ao lado.'
                    : 'Só desta compra, da parcela mais antiga para a mais nova.'
                  : 'Da parcela que vence primeiro para a mais nova, de qualquer compra.'}
              </span>
            </div>
            {(!escolherCompra || contaId !== null) && (
              <div className="rolagem">
                <table className="tabela">
                  <thead>
                    <tr>
                      <th scope="col">Parcela</th>
                      <th scope="col">Situação</th>
                      <th scope="col" className="numero">Faltava</th>
                      <th scope="col" className="numero">Abate</th>
                      <th scope="col" className="numero">Fica</th>
                    </tr>
                  </thead>
                  <tbody>
                    {previa.map(({ parcela: p, conta, abate, fica }) => (
                      <tr key={p.id} className={abate > 0 ? 'receber-abatida' : ''}>
                        <td>
                          <div className="receber-parcela">
                            <strong>
                              {p.numero}/{conta.parcelas.length} · compra de {data(conta.dataDaCompra).substring(0, 5)}
                            </strong>
                            <span className="ajuda">vence {data(p.vencimento)}</span>
                          </div>
                        </td>
                        <td>
                          <SituacaoDaParcela parcela={p} />
                        </td>
                        <td className="numero">{reais(p.saldo)}</td>
                        <td className="numero receber-abate">{abate > 0 ? '− ' + reais(abate) : '—'}</td>
                        <td className="numero">{reais(fica)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <div className="receber-fica">
              <span>Depois deste pagamento, ela fica devendo</span>
              <strong>{reais(ficaDevendo)}</strong>
            </div>
          </section>
        </div>
      )}
    </>
  );
}
