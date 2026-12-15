import { ChevronLeft, ChevronRight, Search, UserPlus, UsersRound } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router';

import { ErroDaApi } from '../api/cliente';
import { listarClientes, type ListaDeClientes } from '../api/clientes';
import { Cabecalho } from '../componentes/Cabecalho';
import { FormularioDeCliente } from '../componentes/FormularioDeCliente';
import { MensagemDeErro } from '../componentes/Mensagens';
import { cpfParcial, reais, telefone } from '../util/formato';
import './Clientes.css';

const POR_PAGINA = 20;

/** Lista de clientes (RF45): busca, saldo e vencido de cada uma, e o cadastro de nova cliente. */
export function Clientes() {
  const navegar = useNavigate();
  const [busca, setBusca] = useState('');
  const [inativas, setInativas] = useState(false);
  const [pagina, setPagina] = useState(0);
  const [lista, setLista] = useState<ListaDeClientes | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [cadastrando, setCadastrando] = useState(false);

  useEffect(() => {
    const espera = setTimeout(() => {
      listarClientes(busca.trim(), inativas, pagina, POR_PAGINA)
        .then((l) => {
          setLista(l);
          setErro(null);
        })
        .catch((e) => setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível carregar as clientes.'));
    }, 250);
    return () => clearTimeout(espera);
  }, [busca, inativas, pagina]);

  const p = lista?.clientes;
  const inicio = p && p.total > 0 ? p.pagina * p.tamanho + 1 : 0;
  const fim = p ? p.pagina * p.tamanho + p.itens.length : 0;

  return (
    <>
      <Cabecalho
        titulo="Clientes"
        subtitulo={lista ? `${lista.ativas} ${lista.ativas === 1 ? 'cliente ativa' : 'clientes ativas'} · ${lista.comSaldo} com saldo no crediário` : 'Carregando…'}
        acoes={
          <button type="button" className="botao" onClick={() => setCadastrando(true)}>
            <UserPlus size={18} aria-hidden="true" />
            Nova cliente
          </button>
        }
      />
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      <div className="clientes">
        <section className="cartao clientes-lista">
          <div className="clientes-filtros">
            <div className="clientes-busca">
              <Search size={18} aria-hidden="true" />
              <input
                className="campo"
                aria-label="Buscar cliente"
                placeholder="Buscar por nome, CPF ou telefone"
                value={busca}
                onChange={(e) => {
                  setBusca(e.target.value);
                  setPagina(0);
                }}
              />
            </div>
            <label className="clientes-inativas">
              <input
                type="checkbox"
                checked={inativas}
                onChange={(e) => {
                  setInativas(e.target.checked);
                  setPagina(0);
                }}
              />
              Mostrar inativas
            </label>
          </div>
          <div className="rolagem">
            <table className="tabela">
              <thead>
                <tr>
                  <th scope="col">Nome</th>
                  <th scope="col">Telefone</th>
                  <th scope="col">CPF</th>
                  <th scope="col" className="numero">Saldo</th>
                  <th scope="col" className="numero">Vencido</th>
                  <th scope="col">
                    <span className="so-leitor">Ação</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {p?.itens.map(({ cliente, familia, saldoDevedor, totalVencido }) => (
                  <tr key={cliente.id} className={cliente.ativo ? '' : 'clientes-inativa'}>
                    <td>
                      <div className="clientes-nome">
                        <Link to={`/clientes/${cliente.id}`}>{cliente.nome}</Link>
                        {familia && (
                          <Link to={`/familias/${cliente.familiaId}`} className="chip chip-marrom clientes-familia">
                            <UsersRound size={12} aria-hidden="true" />
                            {familia}
                          </Link>
                        )}
                        {!cliente.ativo && <span className="chip chip-cinza">Inativa</span>}
                      </div>
                    </td>
                    <td className="clientes-sem-quebra">{telefone(cliente.telefone)}</td>
                    <td className="clientes-sem-quebra clientes-suave">{cpfParcial(cliente.cpf)}</td>
                    <td className="numero">
                      {saldoDevedor > 0 ? <strong>{reais(saldoDevedor)}</strong> : <span className="clientes-suave">{reais(0)}</span>}
                    </td>
                    <td className="numero">
                      {totalVencido > 0 ? <span className="clientes-vencido">{reais(totalVencido)}</span> : <span className="clientes-suave">—</span>}
                    </td>
                    <td className="numero">
                      <Link to={`/clientes/${cliente.id}`} className="clientes-ver">
                        Ver ficha
                        <ChevronRight size={16} aria-hidden="true" />
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {p && p.itens.length === 0 && (
              <p className="ajuda clientes-vazio">
                {busca.trim() ? 'Nenhuma cliente encontrada para essa busca.' : 'Nenhuma cliente cadastrada ainda.'}
              </p>
            )}
          </div>
          {p && p.total > 0 && (
            <div className="clientes-paginacao">
              <span>
                {inicio}–{fim} de {p.total}
              </span>
              <div>
                <button type="button" aria-label="Página anterior" disabled={p.pagina === 0} onClick={() => setPagina(pagina - 1)}>
                  <ChevronLeft size={16} aria-hidden="true" />
                </button>
                <button
                  type="button"
                  aria-label="Próxima página"
                  disabled={p.pagina + 1 >= p.totalDePaginas}
                  onClick={() => setPagina(pagina + 1)}
                >
                  <ChevronRight size={16} aria-hidden="true" />
                </button>
              </div>
            </div>
          )}
        </section>

        {cadastrando && (
          <section className="cartao clientes-form">
            <FormularioDeCliente
              nomeInicial={/\d/.test(busca) ? '' : busca.trim()}
              aoCancelar={() => setCadastrando(false)}
              aoSalvar={(nova) => navegar(`/clientes/${nova.id}`)}
            />
          </section>
        )}
      </div>
    </>
  );
}
