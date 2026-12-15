/** Formatação no padrão brasileiro e leitura dos valores digitados pela usuária. */

const REAIS = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

/** 1234.5 → "R$ 1.234,50" */
export function reais(valor: number): string {
  return REAIS.format(valor).replace(/ /g, ' ');
}

/** Valor com sinal, para diferenças: "+ R$ 5,00" ou "− R$ 5,00". */
export function reaisComSinal(valor: number): string {
  if (valor === 0) return reais(0);
  return (valor > 0 ? '+ ' : '− ') + reais(Math.abs(valor));
}

/** 1234.5 → "1.234,50" (para mostrar dentro de um campo). */
export function numeroBr(valor: number): string {
  return valor.toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/**
 * Lê um valor digitado: aceita "1.234,56", "1234,56", "1234.56", "R$ 50" e "50".
 * Devolve null se não for um número válido.
 */
export function lerValor(texto: string): number | null {
  let limpo = texto.replace(/R\$|\s/g, '');
  if (limpo === '') return null;
  if (limpo.includes(',')) {
    limpo = limpo.replace(/\./g, '').replace(',', '.');
  }
  if (!/^\d+(\.\d{1,2})?$/.test(limpo)) return null;
  return Number(limpo);
}

/** Soma e compara dinheiro em centavos, sem erro de arredondamento. */
export function centavos(valor: number): number {
  return Math.round(valor * 100);
}

/** As datas do backend vêm sem fuso ("2026-12-14T08:12:03"); o navegador lê no horário local. */
export function hora(dataHora: string): string {
  return new Date(dataHora).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
}

export function dataCurta(dataHora: string): string {
  return new Date(dataHora).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' });
}

export function ehHoje(dataHora: string): boolean {
  return new Date(dataHora).toDateString() === new Date().toDateString();
}

/** "79998124411" → "(79) 99812-4411" */
export function telefone(digitos: string | null | undefined): string {
  if (!digitos) return '';
  const d = digitos.replace(/\D/g, '');
  if (d.length === 11) return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
  if (d.length === 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
  return digitos;
}

/** "2027-01-12" (LocalDate) → "12/01/2027" */
export function data(isoData: string): string {
  const [a, m, d] = isoData.substring(0, 10).split('-');
  return `${d}/${m}/${a}`;
}

/** "2026-12-14T16:42:00" → "14/12/2026 16:42" */
export function dataHora(dataHora: string): string {
  return `${data(dataHora)} ${hora(dataHora)}`;
}

/** "12345678901" → "123.456.789-01" */
export function cpf(digitos: string | null | undefined): string {
  if (!digitos) return '';
  const d = digitos.replace(/\D/g, '');
  return d.length === 11 ? `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6, 9)}-${d.slice(9)}` : digitos;
}

/** CPF com o começo e o fim escondidos, para listas: "•••.456.789-••" */
export function cpfParcial(digitos: string | null | undefined): string {
  if (!digitos || digitos.length !== 11) return '—';
  return `•••.${digitos.slice(3, 6)}.${digitos.slice(6, 9)}-••`;
}

/** Vai pondo a máscara enquanto a usuária digita o telefone: "(79) 99812-4411". */
export function mascararTelefone(texto: string): string {
  const d = texto.replace(/\D/g, '').slice(0, 11);
  if (d.length <= 2) return d.length ? `(${d}` : '';
  if (d.length <= 6) return `(${d.slice(0, 2)}) ${d.slice(2)}`;
  if (d.length <= 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
  return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
}

/** Vai pondo a máscara enquanto a usuária digita o CPF: "123.456.789-01". */
export function mascararCpf(texto: string): string {
  const d = texto.replace(/\D/g, '').slice(0, 11);
  if (d.length <= 3) return d;
  if (d.length <= 6) return `${d.slice(0, 3)}.${d.slice(3)}`;
  if (d.length <= 9) return `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6)}`;
  return `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6, 9)}-${d.slice(9)}`;
}

/** "2024-03-10T…" → "março de 2024" */
export function mesEAno(dataHora: string): string {
  return new Date(dataHora).toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' });
}

/** Agora no horário local, no formato que o backend usa ("2026-12-14T20:55:03"). */
export function agoraLocal(): string {
  const agora = new Date();
  return new Date(agora.getTime() - agora.getTimezoneOffset() * 60000).toISOString().substring(0, 19);
}

/** "12345678000190" → "12.345.678/0001-90" */
export function cnpj(digitos: string | null | undefined): string {
  if (!digitos) return '';
  const d = digitos.replace(/\D/g, '');
  return d.length === 14 ? `${d.slice(0, 2)}.${d.slice(2, 5)}.${d.slice(5, 8)}/${d.slice(8, 12)}-${d.slice(12)}` : digitos;
}

/** Vai pondo a máscara enquanto a usuária digita o CNPJ. */
export function mascararCnpj(texto: string): string {
  const d = texto.replace(/\D/g, '').slice(0, 14);
  if (d.length <= 2) return d;
  if (d.length <= 5) return `${d.slice(0, 2)}.${d.slice(2)}`;
  if (d.length <= 8) return `${d.slice(0, 2)}.${d.slice(2, 5)}.${d.slice(5)}`;
  if (d.length <= 12) return `${d.slice(0, 2)}.${d.slice(2, 5)}.${d.slice(5, 8)}/${d.slice(8)}`;
  return `${d.slice(0, 2)}.${d.slice(2, 5)}.${d.slice(5, 8)}/${d.slice(8, 12)}-${d.slice(12)}`;
}

/** Data local no formato do backend ("2026-12-14"), sem passar pelo fuso UTC. */
export function isoDoDia(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

/** "2026-12-14" → Date local (meia-noite), sem o deslocamento de fuso do new Date("2026-12-14"). */
export function diaLocal(iso: string): Date {
  const [a, m, d] = iso.substring(0, 10).split('-').map(Number);
  return new Date(a, m - 1, d);
}

/** Valor curto para eixos e calendário: 850 → "850", 1234 → "1,2 mil". */
export function reaisCurto(valor: number): string {
  if (valor >= 1000) return (valor / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 }) + ' mil';
  return Math.round(valor).toLocaleString('pt-BR');
}

export const NOMES_DOS_MESES = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro'];
