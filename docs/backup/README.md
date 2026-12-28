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

### 1. Google Drive para computador, no modo "Espelhar arquivos"

O sistema roda como serviço do Windows, e um serviço **não enxerga a unidade `G:`** que o Google Drive cria: ela só existe para a usuária que está logada. Por isso o Drive precisa estar no modo **Espelhar arquivos**, que guarda uma cópia de verdade numa pasta do disco `C:`.

1. Instale o [Google Drive para computador](https://www.google.com/drive/download/) e entre com a conta do Google da loja (com verificação em duas etapas ligada: o backup tem CPF e telefone das clientes).
2. Clique no ícone do Drive perto do relógio → engrenagem → **Preferências** → **Pastas no Google Drive** → em "Opções de sincronização do Meu Drive", marque **Espelhar arquivos**.
3. Anote a pasta espelhada que aparece ali, normalmente `C:\Users\<usuária>\Meu Drive` (ou `My Drive`).
4. Não precisa criar a pasta do backup: o sistema cria `Carol Moda\Backups` na primeira vez.

### 2. Arquivo `.env`

Na pasta do sistema, acrescente ao `.env` (use **barras normais `/`**: neste arquivo a barra invertida é caractere especial):

```properties
BACKUP_PASTA=C:/CarolModa/backups
BACKUP_PASTA_NUVEM=C:/Users/Loja/Meu Drive/Carol Moda/Backups
BACKUP_PASTA_HD=
PG_DUMP=C:/Program Files/PostgreSQL/18/bin/pg_dump.exe
BACKUP_MANTER=30
```

Troque `Loja` pelo nome da usuária do Windows (a pasta espelhada do passo 1). Confira o caminho do `pg_dump.exe`: o número da pasta (`18`) é a versão do PostgreSQL instalada.

Na segunda loja (Carol Moda Beachwear), use **outra pasta** no Drive, por exemplo `Carol Moda Beachwear/Backups`, para os backups das duas lojas não se misturarem.

Para usar um HD externo, ligue-o, veja a letra que o Windows deu (ex.: `E:`) e preencha `BACKUP_PASTA_HD=E:/Backups Carol Moda`.

### 3. Testar

1. Abra o sistema, vá em **Configurações › Backup** e clique em **Fazer backup agora**.
2. Confira se o arquivo `carolmoda-AAAA-MM-DD_HHMMSS.dump` apareceu em `C:\CarolModa\backups` e na pasta `Carol Moda\Backups` do Drive (abra drive.google.com no navegador para ver se ele subiu).
3. Faça o teste de restauração abaixo **pelo menos uma vez**. Backup que nunca foi restaurado não garante nada.

## Restaurar um backup

O arquivo `.dump` é restaurado com o `pg_restore`, que vem com o PostgreSQL. O usuário `carolmoda` **não pode criar
bancos** (ver `docs/instalacao/1-criar-banco.sql`): quem cria o banco é o `postgres`, já com o `carolmoda` como dono,
e quem restaura é o `carolmoda`. Restaurar como `postgres` deixaria as tabelas com outro dono, e o sistema não
conseguiria usá-las. Cada comando pede a senha do usuário que vem depois de `-U`.

```powershell
$pg = "C:\Program Files\PostgreSQL\18\bin"
$arquivo = (Get-ChildItem C:\CarolModa\backups\*.dump | Sort-Object Name | Select-Object -Last 1).FullName
```

### Teste de restauração (não mexe no banco da loja)

Restaura num banco separado só para conferir. Pode ser feito com o sistema ligado:

```powershell
& "$pg\createdb.exe" -h localhost -U postgres -O carolmoda carolmoda_teste_restauracao
& "$pg\pg_restore.exe" --no-owner --exit-on-error -h localhost -U carolmoda -d carolmoda_teste_restauracao $arquivo
& "$pg\psql.exe" -h localhost -U carolmoda -d carolmoda_teste_restauracao -c "select count(*) from cliente;"
& "$pg\dropdb.exe" -h localhost -U postgres carolmoda_teste_restauracao
```

Se o número de clientes bater com o do sistema, o backup está bom.

### Restauração de verdade (depois de perder o banco)

O banco atual não é apagado: o `3-preparar-restauracao.sql` o renomeia para `carolmoda_antes_da_restauracao` e cria
um banco novo e vazio no lugar, igual ao do `1-criar-banco.sql`.

1. **Pare o sistema** (`.\carolmoda-servico.exe stop`, no PowerShell como administrador em `C:\CarolModa`) e feche o
   pgAdmin.
2. Prepare o banco novo e restaure:

   ```powershell
   & "$pg\psql.exe" -U postgres -f docs\instalacao\3-preparar-restauracao.sql
   & "$pg\pg_restore.exe" --no-owner --exit-on-error -h localhost -U carolmoda -d carolmoda $arquivo
   ```

3. Inicie o sistema (`.\carolmoda-servico.exe start`) e confira o caixa e o crediário.
4. Dias depois, com tudo certo, apague a cópia: `& "$pg\dropdb.exe" -h localhost -U postgres carolmoda_antes_da_restauracao`.

**Se der errado**, com o sistema parado, volte ao banco de antes:

```powershell
& "$pg\psql.exe" -U postgres -c "DROP DATABASE carolmoda;" -c "ALTER DATABASE carolmoda_antes_da_restauracao RENAME TO carolmoda;" -c "GRANT CONNECT, TEMPORARY ON DATABASE carolmoda TO carolmoda;"
```

> O que aconteceu **depois** do backup restaurado se perde. Por isso o backup roda em todo fechamento de caixa.
