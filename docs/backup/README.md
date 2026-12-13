# Backup do banco de dados

O sistema faz backup sozinho e guarda três cópias:

| Onde | Para quê |
|---|---|
| Pasta neste computador (`BACKUP_PASTA`) | Restaurar rápido depois de um erro |
| Pasta do Google Drive (`BACKUP_PASTA_NUVEM`) | Se o computador quebrar ou for roubado |
| HD externo (`BACKUP_PASTA_HD`, opcional) | Uma cópia fora da internet. HD desligado não é erro |

Cada pasta guarda os últimos `BACKUP_MANTER` backups (30, por padrão). Os mais antigos são apagados sozinhos.

## Quando o backup roda

1. **Logo depois de fechar o caixa**, em segundo plano. A tela não espera.
2. **Ao ligar o computador**, se o último backup com sucesso tiver mais de um dia. O computador fica desligado à noite, então não dá para agendar de madrugada.
3. **No botão "Fazer backup agora"**, em Configurações.

O quadro "Backup" das Configurações mostra o último backup e avisa se ele está atrasado (mais de 2 dias sem sucesso).

## Configurar no computador da loja

### 1. Google Drive para computador

1. Instale o [Google Drive para computador](https://www.google.com/drive/download/) e entre com a conta do Google da loja.
2. Ele cria uma unidade, normalmente `G:`, com a pasta `Meu Drive`.
3. Não precisa criar a pasta do backup: o sistema cria `Carol Moda\Backups` na primeira vez.

### 2. Arquivo `.env`

Na pasta do sistema, acrescente ao `.env` (use **barras normais `/`**: neste arquivo a barra invertida é caractere especial):

```properties
BACKUP_PASTA=C:/CarolModa/backups
BACKUP_PASTA_NUVEM=G:/Meu Drive/Carol Moda/Backups
BACKUP_PASTA_HD=
PG_DUMP=C:/Program Files/PostgreSQL/17/bin/pg_dump.exe
BACKUP_MANTER=30
```

Confira o caminho do `pg_dump.exe`: o número da pasta (`17`) é a versão do PostgreSQL instalada.

Para usar um HD externo, ligue-o, veja a letra que o Windows deu (ex.: `E:`) e preencha `BACKUP_PASTA_HD=E:/Backups Carol Moda`.

### 3. Testar

1. Abra o sistema, vá em **Configurações › Backup** e clique em **Fazer backup agora**.
2. Confira se o arquivo `carolmoda-AAAA-MM-DD_HHMMSS.dump` apareceu em `C:\CarolModa\backups` e em `G:\Meu Drive\Carol Moda\Backups`.
3. Faça o teste de restauração abaixo **pelo menos uma vez**. Backup que nunca foi restaurado não garante nada.

## Restaurar um backup

O arquivo `.dump` é restaurado com o `pg_restore`, que vem com o PostgreSQL. Abra o PowerShell:

```powershell
$env:PGPASSWORD = "senha-do-usuario-carolmoda"
$pg = "C:\Program Files\PostgreSQL\17\bin"
$arquivo = "C:\CarolModa\backups\carolmoda-2026-12-12_180200.dump"
```

### Teste de restauração (não mexe no banco da loja)

Restaura num banco separado só para conferir:

```powershell
& "$pg\createdb.exe" -U carolmoda carolmoda_teste_restauracao
& "$pg\pg_restore.exe" --no-owner -U carolmoda -d carolmoda_teste_restauracao $arquivo
& "$pg\psql.exe" -U carolmoda -d carolmoda_teste_restauracao -c "select count(*) from cliente;"
& "$pg\dropdb.exe" -U carolmoda carolmoda_teste_restauracao
```

Se o número de clientes bater com o do sistema, o backup está bom.

### Restauração de verdade (depois de perder o banco)

1. **Pare o sistema** (serviço "Carol Moda" no Windows) para ninguém usar durante a restauração.
2. Recrie o banco vazio e restaure:

   ```powershell
   & "$pg\dropdb.exe" -U carolmoda --if-exists carolmoda
   & "$pg\createdb.exe" -U carolmoda carolmoda
   & "$pg\pg_restore.exe" --no-owner -U carolmoda -d carolmoda $arquivo
   ```

3. Inicie o sistema de novo e confira o caixa e o crediário.

> O que aconteceu **depois** do backup restaurado se perde. Por isso o backup roda em todo fechamento de caixa.
