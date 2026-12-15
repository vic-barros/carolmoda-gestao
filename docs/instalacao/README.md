# Instalação no computador da loja

O passo a passo completo está no **Guia de instalação e manutenção** (PDF). Esta pasta tem os arquivos que ele usa:

| Arquivo | Para quê |
|---|---|
| `1-criar-banco.sql` | Cria o usuário `carolmoda` (sem poderes de administrador) e o banco da loja |
| `2-ajustar-postgresql.sql` | Segurança (só o próprio computador) e memória para 8 GB |
| `pg_hba.conf` | Só conexões do próprio computador, com senha |
| `carolmoda-servico.xml` | Serviço do Windows (WinSW 2.12): liga com o Windows, reinicia se cair, guarda os logs |
| `verificar-banco.sql` | Verificação mensal: tamanho, limpeza automática, conexões, versões, backups |

O backup está em [`docs/backup`](../backup/README.md).
