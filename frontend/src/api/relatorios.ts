/** Endereços dos arquivos do movimento (RF32). O navegador baixa direto, com a sessão de quem está logada. */
export function enderecoDoMovimento(formato: 'pdf' | 'xlsx', de: string, ate: string): string {
  return `/api/relatorios/movimento.${formato}?` + new URLSearchParams({ de, ate });
}
