import { CircleAlert, Download, FileSpreadsheet, FileUp, Info, RotateCcw, Upload, UserCheck, UserPlus } from 'lucide-react';
import { useEffect, useRef, useState, type DragEvent } from 'react';
import { Link } from 'react-router';

import { ErroDaApi } from '../api/cliente';
import {
  conferirPlanilha,
  ENDERECO_DA_PLANILHA_MODELO,
  importarPlanilha,
  listarImportacoes,
  type ConferenciaDaImportacao,
  type ErroDeLinha,
  type FichaConferida,
  type ImportacaoResumo,
} from '../api/importacao';
import { useNomesDasUsuarias } from '../api/usuarios';
import { Cabecalho } from '../componentes/Cabecalho';
import { MensagemDeAviso, MensagemDeErro, MensagemDeSucesso } from '../componentes/Mensagens';
import { data, dataHora, reais, telefone } from '../util/formato';
import './ImportarFichas.css';

type Filtro = 'todas' | 'erro' | 'aviso';

/**
 * Importação das fichas do crediário em papel (RF37). Três passos: baixar a planilha modelo, enviar para
 * conferir (nada é gravado) e, sem erros, confirmar a importação, que grava tudo de uma vez.
 */
export function ImportarFichas() {
  const nomeDa = useNomesDasUsuarias();
  const campoArquivo = useRef<HTMLInputElement>(null);
  const [arquivo, setArquivo] = useState<File | null>(null);
  const [conferencia, setConferencia] = useState<ConferenciaDaImportacao | null>(null);
  const [conferindo, setConferindo] = useState(false);
  const [confirmando, setConfirmando] = useState(false);
  const [importando, setImportando] = useState(false);
  const [importada, setImportada] = useState<ImportacaoResumo | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [arrastando, setArrastando] = useState(false);
  const [filtro, setFiltro] = useState<Filtro>('todas');
  const [historico, setHistorico] = useState<ImportacaoResumo[]>([]);

  function carregarHistorico() {
    listarImportacoes()
      .then(setHistorico)
      .catch(() => {});
  }

  useEffect(carregarHistorico, []);

  async function conferir(novo: File) {
    setArquivo(novo);
    setConferencia(null);
    setImportada(null);
    setConfirmando(false);
    setErro(null);
    setFiltro('todas');
    setConferindo(true);
    try {
      setConferencia(await conferirPlanilha(novo));
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível conferir a planilha.');
    } finally {
      setConferindo(false);
    }
  }

  async function importar() {
    if (!arquivo) return;
    setImportando(true);
    setErro(null);
    try {
      const resumo = await importarPlanilha(arquivo);
      setImportada(resumo);
      setConferencia(null);
      setConfirmando(false);
      carregarHistorico();
    } catch (e) {
      setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível importar a planilha.');
      setConfirmando(false);
    } finally {
      setImportando(false);
    }
  }

  function recomecar() {
    setArquivo(null);
    setConferencia(null);
    setImportada(null);
    setErro(null);
    if (campoArquivo.current) campoArquivo.current.value = '';
  }

  function soltar(e: DragEvent) {
    e.preventDefault();
    setArrastando(false);
    const solto = e.dataTransfer.files[0];
    if (solto) conferir(solto);
  }

  return (
    <>
      <Cabecalho
        titulo="Importar fichas do papel"
        subtitulo="Passa os crediários anotados em papel para o sistema"
        voltar={{ para: '/configuracoes', texto: 'Configurações' }}
      />

      {importada ? (
        <Importada resumo={importada} aoRecomecar={recomecar} />
      ) : (
        <div className="importar-passos">
          <section className="cartao importar-passo" aria-labelledby="passo-1">
            <span className="importar-numero" aria-hidden="true">
              1
            </span>
            <div className="importar-passo-corpo">
              <h2 id="passo-1">Preencha a planilha modelo</h2>
              <ul className="importar-dicas">
                <li>Uma linha por compra. A cliente com duas compras ocupa duas linhas, com o mesmo nome e telefone.</li>
                <li>Colunas com * são obrigatórias. Em “Valor em aberto”, só o que ela ainda deve.</li>
                <li>Vencimento em branco: um mês depois da compra. Pode ser uma data que já passou.</li>
              </ul>
              <a className="botao botao-secundario" href={ENDERECO_DA_PLANILHA_MODELO} download>
                <Download size={18} aria-hidden="true" />
                Baixar planilha modelo
              </a>
            </div>
          </section>

          <section className="cartao importar-passo" aria-labelledby="passo-2">
            <span className="importar-numero" aria-hidden="true">
              2
            </span>
            <div className="importar-passo-corpo">
              <h2 id="passo-2">Envie para conferir</h2>
              <p className="ajuda">O sistema confere todas as linhas e mostra o que precisa corrigir. Nada é gravado neste passo.</p>
              <label
                className={'importar-soltar' + (arrastando ? ' importar-soltar-ativo' : '')}
                onDragOver={(e) => {
                  e.preventDefault();
                  setArrastando(true);
                }}
                onDragLeave={() => setArrastando(false)}
                onDrop={soltar}
              >
                <input
                  ref={campoArquivo}
                  type="file"
                  className="so-leitor"
                  accept=".xlsx,.csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,text/csv"
                  onChange={(e) => {
                    const escolhido = e.target.files?.[0];
                    if (escolhido) conferir(escolhido);
                    e.target.value = ''; // permite escolher o mesmo arquivo de novo depois de corrigir
                  }}
                />
                {arquivo ? <FileSpreadsheet size={24} aria-hidden="true" /> : <FileUp size={24} aria-hidden="true" />}
                <span>
                  {arquivo ? (
                    <>
                      <strong>{arquivo.name}</strong>
                      <span className="ajuda">{conferindo ? 'Conferindo…' : 'Clique para escolher outro arquivo, ou arraste aqui'}</span>
                    </>
                  ) : (
                    <>
                      <strong>Escolher a planilha</strong>
                      <span className="ajuda">ou arraste o arquivo aqui · Excel (.xlsx) ou .csv</span>
                    </>
                  )}
                </span>
              </label>
            </div>
          </section>

          {erro && <MensagemDeErro>{erro}</MensagemDeErro>}

          {conferencia && (
            <Resultado
              conferencia={conferencia}
              filtro={filtro}
              aoFiltrar={setFiltro}
              confirmando={confirmando}
              importando={importando}
              aoPedirImportacao={() => setConfirmando(true)}
              aoCancelar={() => setConfirmando(false)}
              aoImportar={importar}
              aoEnviarDeNovo={() => campoArquivo.current?.click()}
            />
          )}
        </div>
      )}

      {historico.length > 0 && <Historico lista={historico} nomeDa={nomeDa} />}
    </>
  );
}

interface PropsResultado {
  conferencia: ConferenciaDaImportacao;
  filtro: Filtro;
  aoFiltrar: (f: Filtro) => void;
  confirmando: boolean;
  importando: boolean;
  aoPedirImportacao: () => void;
  aoCancelar: () => void;
  aoImportar: () => void;
  aoEnviarDeNovo: () => void;
}

function Resultado({ conferencia: c, filtro, aoFiltrar, confirmando, importando, aoPedirImportacao, aoCancelar, aoImportar, aoEnviarDeNovo }: PropsResultado) {
  const gerais = c.erros.filter((e) => e.linha === null);
  const porLinha = c.erros.filter((e) => e.linha !== null);
  const comAviso = c.fichas.filter((f) => f.avisos.length > 0).length;
  const comErro = c.fichas.filter((f) => f.temErro).length;
  const fichas = c.fichas.filter((f) => (filtro === 'erro' ? f.temErro : filtro === 'aviso' ? f.avisos.length > 0 : true));

  if (gerais.length > 0) {
    return (
      <section className="cartao importar-passo" aria-labelledby="passo-3">
        <span className="importar-numero importar-numero-erro" aria-hidden="true">
          3
        </span>
        <div className="importar-passo-corpo">
          <h2 id="passo-3">A planilha não pôde ser conferida</h2>
          {gerais.map((e) => (
            <MensagemDeErro key={e.mensagem}>{e.mensagem}</MensagemDeErro>
          ))}
        </div>
      </section>
    );
  }

  return (
    <>
      <section aria-label="Resumo da planilha" className="cartao kpis">
        <div className="kpi">
          <span className="kpi-rotulo">Clientes</span>
          <span className="kpi-valor">{c.fichas.length}</span>
          <span className="kpi-detalhe">
            {c.clientesNovas} {c.clientesNovas === 1 ? 'nova' : 'novas'} · {c.clientesExistentes} já {c.clientesExistentes === 1 ? 'cadastrada' : 'cadastradas'}
          </span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Compras</span>
          <span className="kpi-valor">{c.compras}</span>
          <span className="kpi-detalhe">
            de {c.linhas} {c.linhas === 1 ? 'linha preenchida' : 'linhas preenchidas'}
          </span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Em aberto</span>
          <span className="kpi-valor">{reais(c.valorTotal)}</span>
          <span className="kpi-detalhe">das compras sem erro</span>
        </div>
        <div className="kpi">
          <span className="kpi-rotulo">Já vencido</span>
          <span className={'kpi-valor' + (c.valorVencido > 0 ? ' importar-vermelho' : '')}>{reais(c.valorVencido)}</span>
          <span className="kpi-detalhe">entra como parcela vencida</span>
        </div>
      </section>

      {porLinha.length > 0 && <ErrosPorLinha erros={porLinha} aoEnviarDeNovo={aoEnviarDeNovo} />}

      <section className="cartao importar-fichas" aria-labelledby="fichas-titulo">
        <div className="cartao-titulo importar-fichas-titulo">
          <h2 id="fichas-titulo">Como cada cliente vai entrar</h2>
          {(comErro > 0 || comAviso > 0) && (
            <div className="segmentado" role="group" aria-label="Mostrar">
              <button type="button" aria-pressed={filtro === 'todas'} onClick={() => aoFiltrar('todas')}>
                Todas ({c.fichas.length})
              </button>
              {comErro > 0 && (
                <button type="button" aria-pressed={filtro === 'erro'} onClick={() => aoFiltrar('erro')}>
                  Com erro ({comErro})
                </button>
              )}
              {comAviso > 0 && (
                <button type="button" aria-pressed={filtro === 'aviso'} onClick={() => aoFiltrar('aviso')}>
                  Para conferir ({comAviso})
                </button>
              )}
            </div>
          )}
        </div>
        {c.fichas.length === 0 ? (
          <p className="ajuda importar-vazio">Nenhuma linha está certa ainda. Corrija os erros acima e envie de novo.</p>
        ) : (
          <div className="rolagem">
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Cliente</th>
                  <th scope="col">Família</th>
                  <th scope="col" className="numero">Compras</th>
                  <th scope="col" className="numero">Em aberto</th>
                  <th scope="col" className="numero">Vencido</th>
                  <th scope="col">Observações</th>
                </tr>
              </thead>
              <tbody>
                {fichas.map((f) => (
                  <LinhaDaFicha key={f.linhas[0]} ficha={f} />
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="cartao importar-confirmar">
        {!c.podeImportar ? (
          <MensagemDeAviso>
            Corrija {porLinha.length === 1 ? 'o problema' : `os ${porLinha.length} problemas`} na planilha, salve e envie de novo. Só dá para
            importar quando não sobrar nenhum.
          </MensagemDeAviso>
        ) : !confirmando ? (
          <>
            <p>
              Tudo certo para importar <strong>{c.compras} {c.compras === 1 ? 'compra' : 'compras'}</strong> de{' '}
              <strong>
                {c.fichas.length} {c.fichas.length === 1 ? 'cliente' : 'clientes'}
              </strong>
              , somando <strong>{reais(c.valorTotal)}</strong> em aberto.
            </p>
            <button type="button" className="botao" onClick={aoPedirImportacao}>
              <Upload size={18} aria-hidden="true" />
              Importar
            </button>
          </>
        ) : (
          <div className="importar-confirmacao" role="alertdialog" aria-labelledby="confirmar-titulo" aria-describedby="confirmar-texto">
            <h2 id="confirmar-titulo">Confirmar a importação?</h2>
            <p id="confirmar-texto">
              Vão entrar {c.clientesNovas} {c.clientesNovas === 1 ? 'cliente nova' : 'clientes novas'}
              {c.familiasNovas > 0 && `, ${c.familiasNovas} ${c.familiasNovas === 1 ? 'família nova' : 'famílias novas'}`} e {c.compras}{' '}
              {c.compras === 1 ? 'compra' : 'compras'} no crediário. Depois de importada, uma compra só sai do saldo quando for paga.
            </p>
            <div className="importar-botoes">
              <button type="button" className="botao botao-secundario" onClick={aoCancelar} disabled={importando}>
                Voltar
              </button>
              <button type="button" className="botao" onClick={aoImportar} disabled={importando} autoFocus>
                {importando ? 'Importando…' : 'Confirmar importação'}
              </button>
            </div>
          </div>
        )}
      </section>
    </>
  );
}

function ErrosPorLinha({ erros, aoEnviarDeNovo }: { erros: ErroDeLinha[]; aoEnviarDeNovo: () => void }) {
  const linhas = new Set(erros.map((e) => e.linha)).size;
  return (
    <section className="cartao importar-erros" aria-labelledby="erros-titulo">
      <div className="cartao-titulo importar-erros-titulo">
        <h2 id="erros-titulo">
          <CircleAlert size={18} aria-hidden="true" />
          Corrija na planilha
        </h2>
        <span className="ajuda">
          {erros.length} {erros.length === 1 ? 'problema' : 'problemas'} em {linhas} {linhas === 1 ? 'linha' : 'linhas'}
        </span>
      </div>
      <div className="rolagem">
        <table className="tabela">
          <thead>
            <tr>
              <th scope="col" className="numero">
                Linha
              </th>
              <th scope="col">Coluna</th>
              <th scope="col">O que corrigir</th>
            </tr>
          </thead>
          <tbody>
            {erros.map((e, i) => (
              <tr key={i}>
                <td className="numero">
                  <strong>{e.linha}</strong>
                </td>
                <td className="importar-sem-quebra">{e.coluna ?? '—'}</td>
                <td>{e.mensagem}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="importar-erros-rodape">
        <span className="ajuda">O número da linha é o mesmo que aparece na lateral do Excel.</span>
        <button type="button" className="botao botao-secundario" onClick={aoEnviarDeNovo}>
          <RotateCcw size={18} aria-hidden="true" />
          Enviar a planilha corrigida
        </button>
      </div>
    </section>
  );
}

function LinhaDaFicha({ ficha: f }: { ficha: FichaConferida }) {
  return (
    <tr className={f.temErro ? 'importar-linha-erro' : undefined}>
      <td>
        <div className="importar-cliente">
          <strong>{f.nome}</strong>
          <span className="ajuda">
            {telefone(f.telefone)} · {f.linhas.length === 1 ? `linha ${f.linhas[0]}` : `linhas ${f.linhas.join(', ')}`}
          </span>
          {f.clienteId !== null ? (
            <Link to={`/clientes/${f.clienteId}`} className="chip chip-cinza" target="_blank" rel="noreferrer">
              <UserCheck size={12} aria-hidden="true" />
              Já cadastrada
            </Link>
          ) : (
            <span className="chip chip-verde">
              <UserPlus size={12} aria-hidden="true" />
              Nova
            </span>
          )}
        </div>
      </td>
      <td>
        {f.familia ?? '—'}
        {f.familiaNova && <span className="chip chip-marrom importar-chip">nova</span>}
      </td>
      <td className="numero">{f.compras}</td>
      <td className="numero importar-sem-quebra">{reais(f.valorEmAberto)}</td>
      <td className={'numero importar-sem-quebra' + (f.vencido > 0 ? ' importar-vermelho' : '')}>
        {f.vencido > 0 ? reais(f.vencido) : '—'}
      </td>
      <td>
        <ul className="importar-avisos">
          {f.temErro && (
            <li className="importar-aviso-erro">
              <CircleAlert size={14} aria-hidden="true" />
              Tem linha com erro: corrija e envie de novo.
            </li>
          )}
          {f.avisos.map((a) => (
            <li key={a}>
              <Info size={14} aria-hidden="true" />
              {a}
            </li>
          ))}
          {!f.temErro && f.avisos.length === 0 && f.proximoVencimento && (
            <li className="ajuda">Próximo vencimento {data(f.proximoVencimento)}</li>
          )}
        </ul>
      </td>
    </tr>
  );
}

function Importada({ resumo: r, aoRecomecar }: { resumo: ImportacaoResumo; aoRecomecar: () => void }) {
  return (
    <section className="cartao importar-feita">
      <MensagemDeSucesso>Planilha importada.</MensagemDeSucesso>
      <p>
        Entraram <strong>{r.compras} {r.compras === 1 ? 'compra' : 'compras'}</strong>, somando <strong>{reais(r.valorTotal)}</strong> em
        aberto: {r.clientesNovas} {r.clientesNovas === 1 ? 'cliente nova' : 'clientes novas'}, {r.clientesExistentes}{' '}
        {r.clientesExistentes === 1 ? 'já cadastrada' : 'já cadastradas'}
        {r.familiasNovas > 0 && ` e ${r.familiasNovas} ${r.familiasNovas === 1 ? 'família nova' : 'famílias novas'}`}.
      </p>
      <p className="ajuda">As parcelas já aparecem no Crediário, com os lembretes, e na ficha de cada cliente.</p>
      <div className="importar-botoes importar-botoes-esquerda">
        <Link to="/crediario" className="botao">
          Ver o crediário
        </Link>
        <Link to="/clientes" className="botao botao-secundario">
          Ver clientes
        </Link>
        <button type="button" className="botao botao-secundario" onClick={aoRecomecar}>
          Importar outra planilha
        </button>
      </div>
    </section>
  );
}

function Historico({ lista, nomeDa }: { lista: ImportacaoResumo[]; nomeDa: (id: number) => string }) {
  return (
    <section className="cartao importar-historico" aria-labelledby="historico-titulo">
      <div className="cartao-titulo">
        <h2 id="historico-titulo">Planilhas já importadas</h2>
      </div>
      <div className="rolagem">
        <table className="tabela">
          <thead>
            <tr>
              <th scope="col">Quando</th>
              <th scope="col">Arquivo</th>
              <th scope="col">Clientes</th>
              <th scope="col" className="numero">Compras</th>
              <th scope="col" className="numero">Em aberto</th>
              <th scope="col">Por</th>
            </tr>
          </thead>
          <tbody>
            {lista.map((i) => (
              <tr key={i.id}>
                <td className="importar-sem-quebra">{dataHora(i.importadaEm)}</td>
                <td>{i.arquivo}</td>
                <td>
                  {i.clientesNovas} {i.clientesNovas === 1 ? 'nova' : 'novas'}, {i.clientesExistentes} já{' '}
                  {i.clientesExistentes === 1 ? 'cadastrada' : 'cadastradas'}
                </td>
                <td className="numero">{i.compras}</td>
                <td className="numero importar-sem-quebra">{reais(i.valorTotal)}</td>
                <td>{nomeDa(i.importadaPor)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
