import { Pencil, Plus, Search, UserPlus } from 'lucide-react';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router';

import { ErroDaApi } from '../api/cliente';
import {
  buscarFamilias,
  criarFamilia,
  incluirNaFamilia,
  obterFamilia,
  renomearFamilia,
  retirarDaFamilia,
  type FamiliaResumo,
} from '../api/crediario';
import { BuscaDeCliente } from '../componentes/BuscaDeCliente';
import { Cabecalho } from '../componentes/Cabecalho';
import { MensagemDeErro, MensagemDeSucesso } from '../componentes/Mensagens';
import { data, reais, telefone } from '../util/formato';
import './Familias.css';

const erroDe = (e: unknown, padrao: string) => (e instanceof ErroDaApi ? e.message : padrao);

/** Fichas de família (RF46): cada pessoa paga as próprias compras; a ficha mostra o total da família. */
export function Familias() {
  const params = useParams();
  const idEscolhido = params.id ? Number(params.id) : null;
  const navegar = useNavigate();
  const [busca, setBusca] = useState('');
  const [lista, setLista] = useState<FamiliaResumo[] | null>(null);
  const [familia, setFamilia] = useState<FamiliaResumo | null>(null);
  const [criando, setCriando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);

  const carregarLista = useCallback(() => {
    buscarFamilias(busca.trim())
      .then(setLista)
      .catch((e) => setErro(erroDe(e, 'Não foi possível carregar as famílias.')));
  }, [busca]);

  useEffect(() => {
    const espera = setTimeout(carregarLista, 250);
    return () => clearTimeout(espera);
  }, [carregarLista]);

  // Sem família escolhida no endereço, mostra a primeira da lista.
  useEffect(() => {
    if (idEscolhido === null && lista && lista.length > 0 && !criando) {
      navegar(`/familias/${lista[0].id}`, { replace: true });
    }
  }, [idEscolhido, lista, criando, navegar]);

  useEffect(() => {
    if (idEscolhido === null) {
      setFamilia(null);
      return;
    }
    obterFamilia(idEscolhido)
      .then(setFamilia)
      .catch((e) => setErro(erroDe(e, 'Não foi possível carregar a família.')));
  }, [idEscolhido]);

  /** Depois de mudar a família, atualiza o detalhe e a linha dela na lista. */
  function atualizada(nova: FamiliaResumo) {
    setFamilia(nova);
    setLista((atual) => atual?.map((f) => (f.id === nova.id ? nova : f)) ?? null);
  }

  return (
    <>
      <Cabecalho
        titulo="Famílias"
        subtitulo="Cada pessoa tem o próprio cadastro e paga as próprias compras; a ficha mostra o total da família"
        acoes={
          <button type="button" className="botao" onClick={() => setCriando(true)}>
            <Plus size={18} aria-hidden="true" />
            Nova ficha de família
          </button>
        }
      />
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      <div className="familias">
        <section className="cartao familias-lista">
          <div className="familias-busca">
            <Search size={18} aria-hidden="true" />
            <input className="campo" aria-label="Buscar família" placeholder="Buscar família" value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
          {lista && lista.length === 0 && (
            <p className="ajuda familias-vazio">{busca.trim() ? 'Nenhuma família com esse nome.' : 'Nenhuma ficha de família ainda.'}</p>
          )}
          <ul>
            {lista?.map((f) => (
              <li key={f.id}>
                <Link to={`/familias/${f.id}`} className="familias-item" aria-current={f.id === idEscolhido ? 'page' : undefined}>
                  <div>
                    <span className="familias-nome">{f.nome}</span>
                    <span className="ajuda">{f.membros.length === 1 ? '1 pessoa' : `${f.membros.length} pessoas`}</span>
                  </div>
                  <span className={'familias-valor' + (f.totalVencido > 0 ? ' familias-vencido' : '')}>{reais(f.saldoDevedor)}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>

        <div className="familias-detalhe">
          {criando && (
            <NovaFamilia
              aoCancelar={() => setCriando(false)}
              aoCriar={(nova) => {
                setCriando(false);
                setBusca('');
                carregarLista();
                navegar(`/familias/${nova.id}`);
              }}
            />
          )}
          {familia && <DetalheDaFamilia familia={familia} aoMudar={atualizada} />}
          {!familia && !criando && lista?.length === 0 && (
            <section className="cartao familias-explica">
              <h2>Para que serve a ficha de família</h2>
              <p className="ajuda">
                Quando mãe, filhas e irmãs compram no crediário, cada uma continua com a própria dívida, mas dá para ver numa
                tela só quanto a família deve. Crie a ficha e inclua as pessoas já cadastradas.
              </p>
            </section>
          )}
        </div>
      </div>
    </>
  );
}

function NovaFamilia({ aoCancelar, aoCriar }: { aoCancelar: () => void; aoCriar: (f: FamiliaResumo) => void }) {
  const [nome, setNome] = useState('Família ');
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  async function criar(evento: FormEvent) {
    evento.preventDefault();
    if (!nome.trim() || nome.trim() === 'Família') {
      setErro('Informe o nome da família.');
      return;
    }
    setEnviando(true);
    try {
      aoCriar(await criarFamilia(nome.trim()));
    } catch (e) {
      setErro(erroDe(e, 'Não foi possível criar a família.'));
      setEnviando(false);
    }
  }

  return (
    <form className="cartao familias-nova" onSubmit={criar} noValidate>
      <h2>Nova ficha de família</h2>
      <div className="campo-grupo">
        <label className="rotulo" htmlFor="familia-nome">
          Nome da família
        </label>
        <input id="familia-nome" className="campo" maxLength={100} autoFocus value={nome} onChange={(e) => setNome(e.target.value)} />
        <span className="ajuda">Depois de criar, inclua as pessoas.</span>
      </div>
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      <div className="familias-botoes">
        <button type="button" className="botao botao-secundario" onClick={aoCancelar}>
          Cancelar
        </button>
        <button type="submit" className="botao" disabled={enviando}>
          {enviando ? 'Criando…' : 'Criar ficha'}
        </button>
      </div>
    </form>
  );
}

function DetalheDaFamilia({ familia, aoMudar }: { familia: FamiliaResumo; aoMudar: (f: FamiliaResumo) => void }) {
  const [renomeando, setRenomeando] = useState(false);
  const [nome, setNome] = useState(familia.nome);
  const [incluindo, setIncluindo] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [mensagem, setMensagem] = useState<string | null>(null);

  useEffect(() => {
    setRenomeando(false);
    setIncluindo(false);
    setErro(null);
    setMensagem(null);
    setNome(familia.nome);
  }, [familia.id, familia.nome]);

  /** Faz a mudança e devolve se deu certo. */
  async function executar(acao: () => Promise<FamiliaResumo>, sucesso: string): Promise<boolean> {
    setErro(null);
    setMensagem(null);
    try {
      aoMudar(await acao());
      setMensagem(sucesso);
      return true;
    } catch (e) {
      setErro(erroDe(e, 'Não foi possível concluir.'));
      return false;
    }
  }

  return (
    <>
      <section className="cartao familias-cabecalho">
        <div className="familias-titulo">
          {renomeando ? (
            <form
              className="familias-renomear"
              onSubmit={(e) => {
                e.preventDefault();
                executar(() => renomearFamilia(familia.id, nome.trim()), 'Nome atualizado.').then((ok) => ok && setRenomeando(false));
              }}
            >
              <label className="so-leitor" htmlFor="familia-renomear">
                Nome da família
              </label>
              <input id="familia-renomear" className="campo" maxLength={100} autoFocus value={nome} onChange={(e) => setNome(e.target.value)} />
              <button type="submit" className="botao botao-pequeno">
                Salvar
              </button>
              <button type="button" className="botao botao-secundario botao-pequeno" onClick={() => setRenomeando(false)}>
                Cancelar
              </button>
            </form>
          ) : (
            <h2>{familia.nome}</h2>
          )}
          <span className="ajuda">Criada em {data(familia.criadaEm)}</span>
        </div>
        <div className="familias-totais">
          <div>
            <span className="ajuda">A família deve</span>
            <strong>{reais(familia.saldoDevedor)}</strong>
          </div>
          <div className={familia.totalVencido > 0 ? 'familias-vencido' : ''}>
            <span className="ajuda">Vencido</span>
            <strong>{reais(familia.totalVencido)}</strong>
          </div>
        </div>
        <div className="familias-botoes">
          {!renomeando && (
            <button type="button" className="botao botao-secundario" onClick={() => setRenomeando(true)}>
              <Pencil size={18} aria-hidden="true" />
              Renomear
            </button>
          )}
          <button type="button" className="botao" onClick={() => setIncluindo(true)}>
            <UserPlus size={18} aria-hidden="true" />
            Incluir pessoa
          </button>
        </div>
      </section>

      {mensagem && <MensagemDeSucesso>{mensagem}</MensagemDeSucesso>}
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}

      {incluindo && (
        <section className="cartao familias-incluir">
          <label className="rotulo" htmlFor="familia-incluir">
            Quem vai entrar na {familia.nome}?
          </label>
          <BuscaDeCliente
            id="familia-incluir"
            aoEscolher={(c) => {
              setIncluindo(false);
              executar(() => incluirNaFamilia(familia.id, c.id), `${c.nome} agora faz parte da ${familia.nome}.`);
            }}
          />
          <span className="ajuda">
            A pessoa precisa estar cadastrada em Clientes. Quem já está em outra família precisa sair de lá antes.
          </span>
          <button type="button" className="botao botao-secundario botao-pequeno familias-fechar" onClick={() => setIncluindo(false)}>
            Fechar
          </button>
        </section>
      )}

      <section className="cartao familias-membros">
        {familia.membros.length === 0 ? (
          <p className="ajuda familias-vazio">Ninguém nesta ficha ainda. Use "Incluir pessoa".</p>
        ) : (
          <div className="rolagem">
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Pessoa</th>
                  <th scope="col">Telefone</th>
                  <th scope="col" className="numero">Deve</th>
                  <th scope="col" className="numero">Vencido</th>
                  <th scope="col">
                    <span className="so-leitor">Ação</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {familia.membros.map((m) => (
                  <tr key={m.cliente.id}>
                    <td>
                      <Link to={`/clientes/${m.cliente.id}`} className="familias-pessoa">
                        {m.cliente.nome}
                      </Link>
                    </td>
                    <td className="familias-sem-quebra">{telefone(m.cliente.telefone)}</td>
                    <td className="numero">
                      <strong>{reais(m.saldoDevedor)}</strong>
                    </td>
                    <td className="numero">{m.totalVencido > 0 ? <span className="familias-vencido">{reais(m.totalVencido)}</span> : '—'}</td>
                    <td className="numero">
                      <button
                        type="button"
                        className="botao botao-secundario botao-pequeno"
                        aria-label={`Retirar ${m.cliente.nome} da família`}
                        onClick={() =>
                          executar(
                            () => retirarDaFamilia(familia.id, m.cliente.id),
                            `${m.cliente.nome} saiu da ${familia.nome}. As compras e o que deve continuam no cadastro de ${m.cliente.nome}.`,
                          )
                        }
                      >
                        Retirar
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  );
}
