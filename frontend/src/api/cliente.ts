/**
 * Chamadas à API do Spring Boot. Cuida de três coisas para todas as telas:
 * - o token CSRF (cookie XSRF-TOKEN → cabeçalho X-XSRF-TOKEN) em POST, PUT e DELETE;
 * - a sessão expirada (401), que leva de volta ao login;
 * - as mensagens de erro do backend ({ mensagem, campos }), que viram ErroDaApi.
 */

/** Erro devolvido pela API, já com a mensagem em português para mostrar à usuária. */
export class ErroDaApi extends Error {
  readonly status: number;
  /** Erros de validação por campo (ex.: { telefone: "Informe o telefone com DDD." }). */
  readonly campos: Record<string, string>;

  constructor(status: number, mensagem: string, campos: Record<string, string> = {}) {
    super(mensagem);
    this.status = status;
    this.campos = campos;
  }
}

const MENSAGEM_SEM_CONEXAO = 'Não foi possível falar com o sistema. Confira se ele está aberto neste computador.';

let aoPerderSessao: () => void = () => {};

/** A sessão (SessaoProvider) avisa aqui o que fazer quando o backend responder 401. */
export function quandoPerderSessao(acao: () => void) {
  aoPerderSessao = acao;
}

function lerCookie(nome: string): string | undefined {
  return document.cookie
    .split('; ')
    .find((par) => par.startsWith(nome + '='))
    ?.substring(nome.length + 1);
}

/** Garante que o cookie XSRF-TOKEN existe (o backend só o cria quando alguém pede). */
export async function prepararCsrf(): Promise<void> {
  if (!lerCookie('XSRF-TOKEN')) {
    await fetch('/api/auth/csrf', { credentials: 'same-origin' });
  }
}

async function requisicao<T>(metodo: string, caminho: string, corpo?: unknown): Promise<T> {
  const cabecalhos: Record<string, string> = { Accept: 'application/json' };
  const ehArquivo = corpo instanceof FormData;
  if (corpo !== undefined && !ehArquivo) {
    cabecalhos['Content-Type'] = 'application/json'; // com FormData, o navegador põe o multipart sozinho
  }
  if (metodo !== 'GET') {
    await prepararCsrf();
    const token = lerCookie('XSRF-TOKEN');
    if (token) {
      cabecalhos['X-XSRF-TOKEN'] = decodeURIComponent(token);
    }
  }

  let resposta: Response;
  try {
    resposta = await fetch(caminho, {
      method: metodo,
      headers: cabecalhos,
      credentials: 'same-origin',
      body: corpo === undefined ? undefined : ehArquivo ? corpo : JSON.stringify(corpo),
    });
  } catch {
    throw new ErroDaApi(0, MENSAGEM_SEM_CONEXAO);
  }

  if (resposta.status === 401 && caminho !== '/api/auth/login') {
    aoPerderSessao();
  }
  if (!resposta.ok) {
    const erro = await resposta.json().catch(() => null);
    throw new ErroDaApi(
      resposta.status,
      erro?.mensagem ?? 'Algo deu errado. Tente de novo.',
      erro?.campos ?? {},
    );
  }
  if (resposta.status === 204) {
    return undefined as T;
  }
  return (await resposta.json()) as T;
}

export const api = {
  get: <T>(caminho: string) => requisicao<T>('GET', caminho),
  post: <T>(caminho: string, corpo?: unknown) => requisicao<T>('POST', caminho, corpo),
  put: <T>(caminho: string, corpo?: unknown) => requisicao<T>('PUT', caminho, corpo),
  delete: <T>(caminho: string) => requisicao<T>('DELETE', caminho),
  /** Envia um arquivo (multipart/form-data) no campo informado. */
  enviarArquivo: <T>(caminho: string, campo: string, arquivo: File) => {
    const formulario = new FormData();
    formulario.append(campo, arquivo);
    return requisicao<T>('POST', caminho, formulario);
  },
};
