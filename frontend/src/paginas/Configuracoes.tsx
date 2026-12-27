import { Check, ChevronRight, CircleAlert, CircleCheck, DatabaseBackup, FileSpreadsheet, KeyRound, UserPlus } from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Link } from 'react-router';

import { ErroDaApi } from '../api/cliente';
import {
  fazerBackup,
  obterConfiguracao,
  salvarConfiguracao,
  situacaoDoBackup,
  type BackupResumo,
  type ConfiguracaoDaLoja,
  type SituacaoDaCopia,
  type SituacaoDoBackup,
} from '../api/configuracoes';
import {
  ativarUsuaria,
  criarUsuaria,
  desativarUsuaria,
  listarUsuarias,
  redefinirSenha,
  trocarMinhaSenha,
  type UsuarioResumo,
} from '../api/usuarios';
import { Cabecalho } from '../componentes/Cabecalho';
import { ErroDoCampo, MensagemDeErro, MensagemDeSucesso } from '../componentes/Mensagens';
import { useSessao } from '../sessao/Sessao';
import { cnpj, data, dataCurta, ehHoje, hora, mascararCnpj, mascararTelefone, reais, telefone } from '../util/formato';
import './Configuracoes.css';

const erroDe = (e: unknown, padrao: string) => (e instanceof ErroDaApi ? e.message : padrao);
const MARCACOES = ['{nome}', '{valor}', '{vencimento}', '{loja}', '{chavePix}'];

interface Formulario {
  nomeDaLoja: string;
  razaoSocial: string;
  cnpj: string;
  endereco: string;
  telefone: string;
  chavePix: string;
  diasDeAntecedencia: number;
  textoLembreteAVencer: string;
  textoLembreteVencida: string;
  rodapeDoComprovante: string;
  prazoTrocaDias: number;
  versao: number;
}

function paraFormulario(c: ConfiguracaoDaLoja): Formulario {
  return {
    nomeDaLoja: c.nomeDaLoja,
    razaoSocial: c.razaoSocial ?? '',
    cnpj: cnpj(c.cnpj),
    endereco: c.endereco ?? '',
    telefone: telefone(c.telefone),
    chavePix: c.chavePix ?? '',
    diasDeAntecedencia: c.diasDeAntecedencia,
    textoLembreteAVencer: c.textoLembreteAVencer,
    textoLembreteVencida: c.textoLembreteVencida,
    rodapeDoComprovante: c.rodapeDoComprovante ?? '',
    prazoTrocaDias: c.prazoTrocaDias,
    versao: c.versao,
  };
}

/** Configurações (RF50, RF41, RF51): dados da loja, lembretes, usuárias e backup. */
export function Configuracoes() {
  const [form, setForm] = useState<Formulario | null>(null);
  const [erros, setErros] = useState<Record<string, string>>({});
  const [erro, setErro] = useState<string | null>(null);
  const [mensagem, setMensagem] = useState<string | null>(null);
  const [salvando, setSalvando] = useState(false);
  const [modelo, setModelo] = useState<'aVencer' | 'vencida'>('aVencer');
  const ultimoTexto = useRef<'textoLembreteAVencer' | 'textoLembreteVencida'>('textoLembreteAVencer');
  const textos = {
    textoLembreteAVencer: useRef<HTMLTextAreaElement>(null),
    textoLembreteVencida: useRef<HTMLTextAreaElement>(null),
  };

  useEffect(() => {
    obterConfiguracao()
      .then((c) => setForm(paraFormulario(c)))
      .catch((e) => setErro(erroDe(e, 'Não foi possível carregar as configurações.')));
  }, []);

  if (!form) {
    return (
      <>
        <Cabecalho titulo="Configurações" subtitulo={erro ? undefined : 'Carregando…'} />
        {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      </>
    );
  }

  const mudar = (campo: keyof Formulario, valor: string | number) => {
    setForm({ ...form, [campo]: valor });
    setMensagem(null);
  };

  /** Clicar numa marcação coloca ela onde está o cursor, no último texto de lembrete usado. */
  function inserir(marcacao: string) {
    const campo = ultimoTexto.current;
    const area = textos[campo].current;
    const atual = form![campo];
    const inicio = area?.selectionStart ?? atual.length;
    const fim = area?.selectionEnd ?? atual.length;
    mudar(campo, atual.slice(0, inicio) + marcacao + atual.slice(fim));
    requestAnimationFrame(() => {
      area?.focus();
      area?.setSelectionRange(inicio + marcacao.length, inicio + marcacao.length);
    });
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault();
    setErro(null);
    setMensagem(null);
    const f = form!;
    const novos: Record<string, string> = {};
    if (!f.nomeDaLoja.trim()) novos.nomeDaLoja = 'Informe o nome da loja.';
    const digitosCnpj = f.cnpj.replace(/\D/g, '');
    if (digitosCnpj && digitosCnpj.length !== 14) novos.cnpj = 'O CNPJ tem 14 números.';
    const digitosTelefone = f.telefone.replace(/\D/g, '');
    if (digitosTelefone && digitosTelefone.length < 10) novos.telefone = 'Informe o telefone com DDD.';
    if (!f.textoLembreteAVencer.trim()) novos.textoLembreteAVencer = 'Informe o texto do lembrete.';
    if (!f.textoLembreteVencida.trim()) novos.textoLembreteVencida = 'Informe o texto do lembrete.';
    setErros(novos);
    if (Object.keys(novos).length > 0) return;

    setSalvando(true);
    try {
      const salva = await salvarConfiguracao({
        nomeDaLoja: f.nomeDaLoja.trim(),
        razaoSocial: f.razaoSocial.trim() || null,
        cnpj: digitosCnpj || null,
        endereco: f.endereco.trim() || null,
        telefone: digitosTelefone || null,
        chavePix: f.chavePix.trim() || null,
        diasDeAntecedencia: f.diasDeAntecedencia,
        textoLembreteAVencer: f.textoLembreteAVencer.trim(),
        textoLembreteVencida: f.textoLembreteVencida.trim(),
        rodapeDoComprovante: f.rodapeDoComprovante.trim() || null,
        prazoTrocaDias: f.prazoTrocaDias,
        versao: f.versao,
      });
      setForm(paraFormulario(salva));
      setMensagem('Configurações salvas.');
    } catch (e) {
      if (e instanceof ErroDaApi && Object.keys(e.campos).length > 0) setErros(e.campos);
      else setErro(erroDe(e, 'Não foi possível salvar.'));
    } finally {
      setSalvando(false);
    }
  }

  const campo = (id: keyof Formulario, rotulo: string, props: React.InputHTMLAttributes<HTMLInputElement> = {}, ajuda?: string) => (
    <div className="campo-grupo">
      <label className="rotulo" htmlFor={'cfg-' + id}>
        {rotulo}
      </label>
      <input
        id={'cfg-' + id}
        className="campo"
        value={form[id] as string}
        onChange={(e) => mudar(id, e.target.value)}
        aria-invalid={erros[id] ? true : undefined}
        aria-describedby={erros[id] ? `cfg-${id}-erro` : undefined}
        {...props}
      />
      {ajuda && <span className="ajuda">{ajuda}</span>}
      <ErroDoCampo id={'cfg-' + id} erro={erros[id]} />
    </div>
  );

  const texto = (id: 'textoLembreteAVencer' | 'textoLembreteVencida', rotulo: string) => (
    <div className="campo-grupo">
      <label className="rotulo" htmlFor={'cfg-' + id}>
        {rotulo}
      </label>
      <textarea
        id={'cfg-' + id}
        ref={textos[id]}
        className="campo"
        rows={4}
        maxLength={500}
        value={form[id]}
        onFocus={() => {
          ultimoTexto.current = id;
          setModelo(id === 'textoLembreteAVencer' ? 'aVencer' : 'vencida');
        }}
        onChange={(e) => mudar(id, e.target.value)}
        aria-invalid={erros[id] ? true : undefined}
      />
      <ErroDoCampo id={'cfg-' + id} erro={erros[id]} />
    </div>
  );

  return (
    <>
      <Cabecalho
        titulo="Configurações"
        subtitulo="Dados da loja, lembretes, usuárias e backup"
        acoes={
          <button type="submit" form="configuracoes" className="botao" disabled={salvando}>
            <Check size={18} aria-hidden="true" />
            {salvando ? 'Salvando…' : 'Salvar alterações'}
          </button>
        }
      />
      {mensagem && <MensagemDeSucesso>{mensagem}</MensagemDeSucesso>}
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      <div className="config">
        <div className="config-principal">
          <form id="configuracoes" onSubmit={salvar} noValidate className="config-form">
            <section className="cartao config-secao">
              <div>
                <h2>Dados da loja</h2>
                <p className="ajuda">Aparecem no comprovante e no recibo.</p>
              </div>
              <div className="config-grade">
                {campo('nomeDaLoja', 'Nome da loja', { maxLength: 100 })}
                {campo('razaoSocial', 'Razão social', { maxLength: 150 })}
                {campo('cnpj', 'CNPJ', { inputMode: 'numeric', placeholder: '00.000.000/0000-00', onChange: (e) => mudar('cnpj', mascararCnpj(e.target.value)) })}
                {campo('telefone', 'Telefone', { inputMode: 'tel', placeholder: '(79) 3211-4455', onChange: (e) => mudar('telefone', mascararTelefone(e.target.value)) })}
                <div className="config-inteira">{campo('endereco', 'Endereço', { maxLength: 200 })}</div>
                {campo('chavePix', 'Chave Pix', { maxLength: 100 }, 'Pode aparecer nos lembretes com {chavePix}.')}
                {campo('rodapeDoComprovante', 'Rodapé do comprovante', { maxLength: 300 })}
              </div>
            </section>

            <section className="cartao config-secao">
              <div>
                <h2>Lembretes do crediário</h2>
                <p className="ajuda">Textos que vão para o WhatsApp. As marcações são trocadas pelos dados de cada cliente.</p>
              </div>
              <div className="campo-grupo config-dias">
                <label className="rotulo" htmlFor="cfg-dias">
                  Avisar quantos dias antes
                </label>
                <select
                  id="cfg-dias"
                  className="campo"
                  value={form.diasDeAntecedencia}
                  onChange={(e) => mudar('diasDeAntecedencia', Number(e.target.value))}
                >
                  {Array.from({ length: 16 }, (_, n) => (
                    <option key={n} value={n}>
                      {n === 0 ? 'Só no dia' : n === 1 ? '1 dia' : `${n} dias`}
                    </option>
                  ))}
                </select>
              </div>
              <div className="config-marcacoes">
                <span className="ajuda">Marcações (clique para inserir):</span>
                {MARCACOES.map((m) => (
                  <button key={m} type="button" className="chip chip-cinza config-marcacao" onClick={() => inserir(m)}>
                    {m}
                  </button>
                ))}
              </div>
              <div className="config-grade">
                {texto('textoLembreteAVencer', 'Parcela a vencer')}
                {texto('textoLembreteVencida', 'Parcela vencida')}
              </div>
            </section>
            <section className="cartao config-secao">
              <div>
                <h2>Trocas e devoluções</h2>
                <p className="ajuda">
                  Até quantos dias depois da compra a cliente pode trocar ou devolver. Em datas especiais (fim de ano, São João) dá para
                  aumentar aqui e voltar depois.
                </p>
              </div>
              <div className="campo-grupo config-dias">
                <label className="rotulo" htmlFor="cfg-prazo">
                  Prazo para troca
                </label>
                <select id="cfg-prazo" className="campo" value={form.prazoTrocaDias} onChange={(e) => mudar('prazoTrocaDias', Number(e.target.value))}>
                  {[...new Set([0, 1, 2, 3, 5, 7, 10, 15, 20, 30, 45, 60, 90, form.prazoTrocaDias])]
                    .sort((a, b) => a - b)
                    .map((n) => (
                      <option key={n} value={n}>
                        {n === 0 ? 'Só no dia da compra' : n === 1 ? '1 dia' : `${n} dias`}
                      </option>
                    ))}
                </select>
              </div>
              <p className="ajuda">Na devolução, quem está no caixa escolhe se devolve em dinheiro ou se vira crédito no cadastro da cliente.</p>
            </section>
          </form>

          <Usuarias />
        </div>

        <div className="config-lateral">
          <Previa form={form} modelo={modelo} aoMudarModelo={setModelo} />
          <Backup />
          <section className="cartao config-secao">
            <h2>Ferramentas</h2>
            <Link to="/configuracoes/importar" className="config-ferramenta">
              <span className="icone-quadrado">
                <FileSpreadsheet size={20} aria-hidden="true" />
              </span>
              <div>
                <strong>Importar fichas do papel</strong>
                <span className="ajuda">Passa os crediários da planilha para o sistema</span>
              </div>
              <ChevronRight size={18} aria-hidden="true" />
            </Link>
          </section>
        </div>
      </div>
    </>
  );
}

/** Mostra o lembrete como a cliente vai receber, com dados de exemplo. */
function Previa({ form, modelo, aoMudarModelo }: { form: Formulario; modelo: 'aVencer' | 'vencida'; aoMudarModelo: (m: 'aVencer' | 'vencida') => void }) {
  const dia = new Date();
  dia.setDate(dia.getDate() + (modelo === 'aVencer' ? form.diasDeAntecedencia : -5));
  const iso = `${dia.getFullYear()}-${String(dia.getMonth() + 1).padStart(2, '0')}-${String(dia.getDate()).padStart(2, '0')}`;
  const modeloTexto = modelo === 'aVencer' ? form.textoLembreteAVencer : form.textoLembreteVencida;
  const mensagem = modeloTexto
    .replaceAll('{nome}', 'Josefa')
    .replaceAll('{valor}', reais(98))
    .replaceAll('{vencimento}', data(iso))
    .replaceAll('{loja}', form.nomeDaLoja || 'a loja')
    .replaceAll('{chavePix}', form.chavePix || '(chave Pix não cadastrada)');
  return (
    <section className="cartao config-secao">
      <h2>Prévia do lembrete</h2>
      <div className="segmentado" role="group" aria-label="Qual lembrete">
        <button type="button" aria-pressed={modelo === 'aVencer'} onClick={() => aoMudarModelo('aVencer')}>
          A vencer
        </button>
        <button type="button" aria-pressed={modelo === 'vencida'} onClick={() => aoMudarModelo('vencida')}>
          Vencida
        </button>
      </div>
      <div className="config-balao">{mensagem}</div>
      <span className="ajuda">Exemplo com a cliente Josefa e uma parcela de R$ 98,00.</span>
    </section>
  );
}

function Usuarias() {
  const { usuaria: eu } = useSessao();
  const [lista, setLista] = useState<UsuarioResumo[]>([]);
  const [nova, setNova] = useState(false);
  const [senhaDe, setSenhaDe] = useState<number | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [mensagem, setMensagem] = useState<string | null>(null);

  const carregar = () =>
    listarUsuarias()
      .then(setLista)
      .catch((e) => setErro(erroDe(e, 'Não foi possível carregar as usuárias.')));
  useEffect(() => {
    carregar();
  }, []);

  async function executar(acao: () => Promise<unknown>, sucesso: string) {
    setErro(null);
    setMensagem(null);
    try {
      await acao();
      setMensagem(sucesso);
      await carregar();
      return true;
    } catch (e) {
      setErro(erroDe(e, 'Não foi possível concluir.'));
      return false;
    }
  }

  return (
    <section className="cartao config-usuarias">
      <div className="config-usuarias-topo">
        <div>
          <h2>Usuárias</h2>
          <p className="ajuda">Todas são donas e têm acesso a tudo. Cada uma entra com o próprio login.</p>
        </div>
        <button type="button" className="botao botao-secundario" onClick={() => setNova(true)}>
          <UserPlus size={18} aria-hidden="true" />
          Nova usuária
        </button>
      </div>
      {mensagem && (
        <div className="config-aviso">
          <MensagemDeSucesso>{mensagem}</MensagemDeSucesso>
        </div>
      )}
      {erro && (
        <div className="config-aviso">
          <MensagemDeErro>{erro}</MensagemDeErro>
        </div>
      )}
      {nova && (
        <NovaUsuaria
          aoCancelar={() => setNova(false)}
          aoCriar={(nome, login, senha) =>
            executar(() => criarUsuaria(nome, login, senha), `${nome} já pode entrar com o login "${login.toLowerCase()}".`).then(
              (ok) => ok && setNova(false),
            )
          }
        />
      )}
      <div className="rolagem">
        <table className="tabela">
          <thead>
            <tr>
              <th scope="col">Nome</th>
              <th scope="col">Login</th>
              <th scope="col">Situação</th>
              <th scope="col">
                <span className="so-leitor">Ações</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {lista.map((u) => {
              const souEu = u.id === eu?.id;
              return (
                <tr key={u.id}>
                  <td>
                    <strong>{u.nome}</strong>
                  </td>
                  <td>{u.login}</td>
                  <td>{u.ativo ? <span className="chip chip-verde">Ativa</span> : <span className="chip chip-cinza">Desativada</span>}</td>
                  <td className="numero">
                    {senhaDe === u.id ? (
                      <NovaSenha
                        minha={souEu}
                        aoCancelar={() => setSenhaDe(null)}
                        aoSalvar={(atual, novaSenha) =>
                          executar(
                            () => (souEu ? trocarMinhaSenha(atual, novaSenha) : redefinirSenha(u.id, novaSenha)),
                            souEu ? 'Sua senha foi trocada.' : `Senha de ${u.nome} redefinida. Avise a nova senha a ela.`,
                          ).then((ok) => ok && setSenhaDe(null))
                        }
                      />
                    ) : (
                      <div className="config-acoes">
                        {souEu && <span className="ajuda">Você</span>}
                        <button type="button" className="botao botao-secundario botao-pequeno" onClick={() => setSenhaDe(u.id)}>
                          <KeyRound size={16} aria-hidden="true" />
                          {souEu ? 'Trocar minha senha' : 'Redefinir senha'}
                        </button>
                        {!souEu && (
                          <button
                            type="button"
                            className="botao botao-secundario botao-pequeno"
                            onClick={() =>
                              u.ativo
                                ? executar(() => desativarUsuaria(u.id), `${u.nome} não consegue mais entrar. O histórico dela continua.`)
                                : executar(() => ativarUsuaria(u.id), `${u.nome} pode entrar de novo.`)
                            }
                          >
                            {u.ativo ? 'Desativar' : 'Reativar'}
                          </button>
                        )}
                      </div>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </section>
  );
}

function NovaUsuaria({ aoCancelar, aoCriar }: { aoCancelar: () => void; aoCriar: (nome: string, login: string, senha: string) => void }) {
  const [nome, setNome] = useState('');
  const [login, setLogin] = useState('');
  const [senha, setSenha] = useState('');
  const [erro, setErro] = useState<string | null>(null);
  function enviar(e: FormEvent) {
    e.preventDefault();
    if (!nome.trim() || !login.trim()) return setErro('Informe o nome e o login.');
    if (senha.trim().length < 6) return setErro('A senha precisa ter pelo menos 6 caracteres.');
    setErro(null);
    aoCriar(nome.trim(), login.trim(), senha);
  }
  return (
    <form className="config-nova-usuaria" onSubmit={enviar} noValidate>
      <div className="campo-grupo">
        <label className="rotulo" htmlFor="nu-nome">
          Nome
        </label>
        <input id="nu-nome" className="campo" maxLength={100} autoFocus value={nome} onChange={(e) => setNome(e.target.value)} />
      </div>
      <div className="campo-grupo">
        <label className="rotulo" htmlFor="nu-login">
          Login
        </label>
        <input id="nu-login" className="campo" maxLength={50} autoComplete="off" value={login} onChange={(e) => setLogin(e.target.value)} />
      </div>
      <div className="campo-grupo">
        <label className="rotulo" htmlFor="nu-senha">
          Senha inicial
        </label>
        <input id="nu-senha" className="campo" type="password" autoComplete="new-password" value={senha} onChange={(e) => setSenha(e.target.value)} />
      </div>
      <div className="config-nova-botoes">
        {erro && <span className="erro-campo">{erro}</span>}
        <button type="button" className="botao botao-secundario" onClick={aoCancelar}>
          Cancelar
        </button>
        <button type="submit" className="botao">
          Criar usuária
        </button>
      </div>
    </form>
  );
}

function NovaSenha({ minha, aoCancelar, aoSalvar }: { minha: boolean; aoCancelar: () => void; aoSalvar: (atual: string, nova: string) => void }) {
  const [atual, setAtual] = useState('');
  const [nova, setNova] = useState('');
  const [erro, setErro] = useState<string | null>(null);
  function enviar(e: FormEvent) {
    e.preventDefault();
    if (minha && !atual) return setErro('Informe a senha atual.');
    if (nova.trim().length < 6) return setErro('A nova senha precisa ter pelo menos 6 caracteres.');
    setErro(null);
    aoSalvar(atual, nova);
  }
  return (
    <form className="config-senha" onSubmit={enviar} noValidate>
      {minha && (
        <input
          className="campo"
          type="password"
          aria-label="Senha atual"
          placeholder="Senha atual"
          autoComplete="current-password"
          autoFocus
          value={atual}
          onChange={(e) => setAtual(e.target.value)}
        />
      )}
      <input
        className="campo"
        type="password"
        aria-label="Nova senha"
        placeholder="Nova senha"
        autoComplete="new-password"
        autoFocus={!minha}
        value={nova}
        onChange={(e) => setNova(e.target.value)}
      />
      <div>
        <button type="button" className="botao botao-secundario botao-pequeno" onClick={aoCancelar}>
          Cancelar
        </button>
        <button type="submit" className="botao botao-pequeno">
          Salvar senha
        </button>
      </div>
      {erro && <span className="erro-campo">{erro}</span>}
    </form>
  );
}

const MOTIVO: Record<string, string> = {
  FECHAMENTO_DO_CAIXA: 'Feito ao fechar o caixa',
  INICIALIZACAO: 'Feito ao ligar o sistema',
  MANUAL: 'Feito pelo botão',
};

function copia(nome: string, s: SituacaoDaCopia): string {
  switch (s) {
    case 'OK':
      return `cópia ${nome} feita`;
    case 'PASTA_INDISPONIVEL':
      return `${nome}: pasta indisponível`;
    case 'FALHOU':
      return `${nome}: a cópia falhou`;
    default:
      return '';
  }
}

function quando(b: BackupResumo): string {
  const em = b.concluidoEm ?? b.iniciadoEm;
  return ehHoje(em) ? `hoje, ${hora(em)}` : `${dataCurta(em)}, ${hora(em)}`;
}

function Backup() {
  const [situacao, setSituacao] = useState<SituacaoDoBackup | null>(null);
  const [fazendo, setFazendo] = useState(false);
  const [resultado, setResultado] = useState<BackupResumo | null>(null);
  const [erro, setErro] = useState<string | null>(null);

  const carregar = () =>
    situacaoDoBackup()
      .then(setSituacao)
      .catch((e) => setErro(erroDe(e, 'Não foi possível ver o backup.')));
  useEffect(() => {
    carregar();
  }, []);

  async function agora() {
    setFazendo(true);
    setErro(null);
    setResultado(null);
    try {
      setResultado(await fazerBackup());
      await carregar();
    } catch (e) {
      setErro(erroDe(e, 'Não foi possível fazer o backup.'));
    } finally {
      setFazendo(false);
    }
  }

  const ultimo = situacao?.ultimoComSucesso;
  const copias = ultimo ? [copia('na nuvem', ultimo.copiaNuvem), copia('no HD', ultimo.copiaHd)].filter(Boolean).join(' · ') : '';
  return (
    <section className="cartao config-secao">
      <h2>Backup</h2>
      {situacao && (
        <div className="config-backup">
          {situacao.emDia ? (
            <CircleCheck size={18} aria-hidden="true" className="config-ok" />
          ) : (
            <CircleAlert size={18} aria-hidden="true" className="config-alerta" />
          )}
          <div>
            <strong>{ultimo ? `Último backup ${quando(ultimo)}` : 'Nenhum backup feito ainda'}</strong>
            {ultimo && (
              <span className="ajuda">
                {MOTIVO[ultimo.motivo] ?? ''}
                {copias ? ' · ' + copias : ''}
              </span>
            )}
            {!situacao.emDia && ultimo && <span className="erro-campo">O último backup tem mais de 2 dias. Faça um agora.</span>}
          </div>
        </div>
      )}
      {situacao && situacao.pastaNuvem && !situacao.nuvemDisponivel && (
        <span className="erro-campo">A pasta do Google Drive não está acessível agora. Confira se o Google Drive está aberto.</span>
      )}
      {situacao && !situacao.pastaNuvem && <span className="ajuda">Pasta da nuvem não configurada (só fica a cópia neste computador).</span>}
      <p className="ajuda">Roda sozinho ao fechar o caixa e ao ligar o sistema, se o último tiver mais de um dia.</p>
      {resultado &&
        (resultado.situacao === 'SUCESSO' ? (
          <MensagemDeSucesso>Backup feito agora ({copias || 'cópia neste computador'}).</MensagemDeSucesso>
        ) : (
          <MensagemDeErro>O backup falhou: {resultado.erro}</MensagemDeErro>
        ))}
      {erro && <MensagemDeErro>{erro}</MensagemDeErro>}
      <button type="button" className="botao botao-secundario" onClick={agora} disabled={fazendo}>
        <DatabaseBackup size={18} aria-hidden="true" />
        {fazendo ? 'Fazendo backup…' : 'Fazer backup agora'}
      </button>
    </section>
  );
}
