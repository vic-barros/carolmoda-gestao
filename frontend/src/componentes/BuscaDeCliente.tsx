import { Search, User, UserPlus, X } from 'lucide-react';
import { useEffect, useId, useState } from 'react';

import { buscarClientes, type ClienteResumo } from '../api/clientes';
import { telefone } from '../util/formato';
import './BuscaDeCliente.css';

interface Props {
  id: string;
  aoEscolher: (cliente: ClienteResumo) => void;
  /** Quando informado, a lista termina com "Cadastrar nova cliente" (recebe o que foi digitado). */
  aoCadastrar?: (termo: string) => void;
}

/** Campo de busca de cliente por nome, telefone ou CPF, com a lista de resultados embaixo (combobox). */
export function BuscaDeCliente({ id, aoEscolher, aoCadastrar }: Props) {
  const [termo, setTermo] = useState('');
  const [resultados, setResultados] = useState<ClienteResumo[]>([]);
  const [buscou, setBuscou] = useState(false);
  const [ativo, setAtivo] = useState(0);
  const lista = useId();

  useEffect(() => {
    const t = termo.trim();
    if (t.length < 2) {
      setResultados([]);
      setBuscou(false);
      return;
    }
    const espera = setTimeout(() => {
      buscarClientes(t)
        .then((p) => {
          setResultados(p.itens);
          setAtivo(0);
          setBuscou(true);
        })
        .catch(() => setResultados([]));
    }, 250);
    return () => clearTimeout(espera);
  }, [termo]);

  function escolher(c: ClienteResumo) {
    aoEscolher(c);
    setTermo('');
    setResultados([]);
    setBuscou(false);
  }

  const aberto = resultados.length > 0 || (buscou && termo.trim().length >= 2);
  // A opção de cadastrar fica no fim da lista e também anda com as setas.
  const opcoes = resultados.length + (aoCadastrar && aberto ? 1 : 0);

  function cadastrar() {
    const digitado = termo.trim();
    setTermo('');
    setResultados([]);
    setBuscou(false);
    aoCadastrar?.(/\d/.test(digitado) ? '' : digitado);
  }

  function teclado(e: React.KeyboardEvent) {
    if (opcoes === 0) return;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setAtivo((ativo + 1) % opcoes);
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setAtivo((ativo - 1 + opcoes) % opcoes);
    } else if (e.key === 'Enter') {
      e.preventDefault();
      if (ativo < resultados.length) escolher(resultados[ativo]);
      else cadastrar();
    } else if (e.key === 'Escape') {
      setResultados([]);
      setBuscou(false);
    }
  }
  return (
    <div className="busca-cliente">
      <Search size={18} aria-hidden="true" className="busca-cliente-lupa" />
      <input
        id={id}
        className="campo"
        role="combobox"
        aria-expanded={aberto}
        aria-controls={lista}
        aria-autocomplete="list"
        aria-activedescendant={opcoes > 0 ? `${lista}-${ativo}` : undefined}
        autoComplete="off"
        placeholder="Nome, telefone ou CPF"
        value={termo}
        onChange={(e) => setTermo(e.target.value)}
        onKeyDown={teclado}
      />
      {termo && (
        <button type="button" className="busca-cliente-limpar" aria-label="Limpar busca" onClick={() => setTermo('')}>
          <X size={16} aria-hidden="true" />
        </button>
      )}
      {aberto && (
        <ul id={lista} role="listbox" className="busca-cliente-lista">
          {resultados.length === 0 && <li className="busca-cliente-vazio">Nenhuma cliente encontrada.</li>}
          {resultados.map((c, i) => (
            <li
              key={c.id}
              id={`${lista}-${i}`}
              role="option"
              aria-selected={i === ativo}
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => escolher(c)}
              onMouseEnter={() => setAtivo(i)}
            >
              <User size={16} aria-hidden="true" />
              <span className="busca-cliente-nome">{c.nome}</span>
              <span className="ajuda">{telefone(c.telefone)}</span>
            </li>
          ))}
          {aoCadastrar && (
            <li
              id={`${lista}-${resultados.length}`}
              role="option"
              aria-selected={ativo === resultados.length}
              className="busca-cliente-cadastrar"
              onMouseDown={(e) => e.preventDefault()}
              onClick={cadastrar}
              onMouseEnter={() => setAtivo(resultados.length)}
            >
              <UserPlus size={16} aria-hidden="true" />
              Cadastrar nova cliente
            </li>
          )}
        </ul>
      )}
    </div>
  );
}
