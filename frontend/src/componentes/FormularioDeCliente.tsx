import { useState, type KeyboardEvent } from 'react';

import { ErroDaApi } from '../api/cliente';
import { alterarCliente, cadastrarCliente, type ClienteResumo } from '../api/clientes';
import { cpf, mascararCpf, mascararTelefone, telefone } from '../util/formato';
import { ErroDoCampo, MensagemDeErro } from './Mensagens';
import './FormularioDeCliente.css';

interface Props {
  /** Sem cliente, cadastra uma nova; com cliente, altera os dados dela. */
  cliente?: ClienteResumo;
  /** Nome já digitado na busca, para não precisar escrever de novo. */
  nomeInicial?: string;
  aoSalvar: (cliente: ClienteResumo) => void;
  aoCancelar: () => void;
}

/** Cadastro e alteração de cliente (RF45). Usado na tela de clientes, na ficha e na venda. */
export function FormularioDeCliente({ cliente, nomeInicial, aoSalvar, aoCancelar }: Props) {
  const [nome, setNome] = useState(cliente?.nome ?? nomeInicial ?? '');
  const [fone, setFone] = useState(telefone(cliente?.telefone));
  const [documento, setDocumento] = useState(cpf(cliente?.cpf));
  const [endereco, setEndereco] = useState(cliente?.endereco ?? '');
  const [observacoes, setObservacoes] = useState(cliente?.observacoes ?? '');
  const [erros, setErros] = useState<Record<string, string>>({});
  const [erro, setErro] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  async function salvar() {
    const novos: Record<string, string> = {};
    if (!nome.trim()) novos.nome = 'Informe o nome.';
    const digitos = fone.replace(/\D/g, '');
    if (digitos.length < 10) novos.telefone = 'Informe o telefone com DDD.';
    const digitosCpf = documento.replace(/\D/g, '');
    if (digitosCpf && digitosCpf.length !== 11) novos.cpf = 'O CPF tem 11 números.';
    setErros(novos);
    setErro(null);
    if (Object.keys(novos).length > 0) return;

    const dados = {
      nome: nome.trim(),
      telefone: digitos,
      cpf: digitosCpf || undefined,
      endereco: endereco.trim() || undefined,
      observacoes: observacoes.trim() || undefined,
      versao: cliente?.versao,
    };
    setEnviando(true);
    try {
      aoSalvar(cliente ? await alterarCliente(cliente.id, dados) : await cadastrarCliente(dados));
    } catch (e) {
      if (e instanceof ErroDaApi && Object.keys(e.campos).length > 0) {
        setErros(e.campos);
      } else {
        setErro(e instanceof ErroDaApi ? e.message : 'Não foi possível salvar.');
      }
    } finally {
      setEnviando(false);
    }
  }

  const campo = (id: string, rotulo: string, elemento: React.ReactNode) => (
    <div className="campo-grupo">
      <label className="rotulo" htmlFor={'cli-' + id}>
        {rotulo}
      </label>
      {elemento}
      <ErroDoCampo id={'cli-' + id} erro={erros[id]} />
    </div>
  );
  const invalido = (id: string) => ({
    'aria-invalid': erros[id] ? true : undefined,
    'aria-describedby': erros[id] ? `cli-${id}-erro` : undefined,
  });

  /** Enter salva (menos na observação, onde Enter quebra a linha). */
  function teclado(e: KeyboardEvent) {
    if (e.key === 'Enter' && !(e.target instanceof HTMLTextAreaElement)) {
      e.preventDefault();
      salvar();
    }
  }

  // É um bloco, e não um <form>, porque também aparece dentro do formulário da venda (HTML não aceita form dentro de form).
  return (
    <div className="form-cliente" role="group" aria-labelledby="cli-titulo" onKeyDown={teclado}>
      <h2 id="cli-titulo">{cliente ? 'Alterar dados' : 'Nova cliente'}</h2>
      {campo(
        'nome',
        'Nome *',
        <input id="cli-nome" className="campo" maxLength={120} autoFocus autoComplete="off" value={nome} onChange={(e) => setNome(e.target.value)} {...invalido('nome')} />,
      )}
      {campo(
        'telefone',
        'Telefone com DDD *',
        <input
          id="cli-telefone"
          className="campo"
          inputMode="tel"
          placeholder="(79) 99999-9999"
          value={fone}
          onChange={(e) => setFone(mascararTelefone(e.target.value))}
          {...invalido('telefone')}
        />,
      )}
      {campo(
        'cpf',
        'CPF',
        <input
          id="cli-cpf"
          className="campo"
          inputMode="numeric"
          placeholder="000.000.000-00"
          value={documento}
          onChange={(e) => setDocumento(mascararCpf(e.target.value))}
          {...invalido('cpf')}
        />,
      )}
      {campo(
        'endereco',
        'Endereço',
        <input id="cli-endereco" className="campo" maxLength={200} value={endereco} onChange={(e) => setEndereco(e.target.value)} {...invalido('endereco')} />,
      )}
      {campo(
        'observacoes',
        'Observações',
        <textarea
          id="cli-observacoes"
          className="campo"
          rows={2}
          maxLength={500}
          placeholder="Ex.: prefere ser chamada à tarde"
          value={observacoes}
          onChange={(e) => setObservacoes(e.target.value)}
          {...invalido('observacoes')}
        />,
      )}
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      <div className="form-cliente-botoes">
        <button type="button" className="botao botao-secundario" onClick={aoCancelar}>
          Cancelar
        </button>
        <button type="button" className="botao" disabled={enviando} onClick={salvar}>
          {enviando ? 'Salvando…' : 'Salvar cliente'}
        </button>
      </div>
    </div>
  );
}
