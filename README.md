<p align="center">
  <img src="docs/assets/logo.png" alt="Logo By Carol" width="160">
</p>

<h1 align="center">Sistema Carol Moda</h1>

<p align="center">
  Caixa, crediário e vendas para uma loja de moda de pequeno porte.<br>
  Roda no computador do balcão e funciona sem internet.
</p>

<p align="center">
  <img alt="Java" src="https://img.shields.io/badge/Java-21-5A4424">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-4.2-2E6A50">
  <img alt="React" src="https://img.shields.io/badge/React-19-2E6A50">
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-local-4A3F33">
  <img alt="Status" src="https://img.shields.io/badge/fase%201-instala%C3%A7%C3%A3o%20em%20janeiro%2F2027-B8956A">
</p>

<p align="center">
  <img src="docs/assets/telas/02-inicio.png" alt="Tela de início: vendas do dia, formas de pagamento, calendário e crediário" width="100%">
</p>

---

## Sobre o projeto

A loja vende roupa feminina e infantil, calçados, bolsas, mochilas e acessórios, e hoje controla o caixa e o crediário em papel. Este sistema substitui esse controle manual e, aos poucos, também o sistema atual da loja.

O sistema roda **no próprio computador do balcão e funciona sem internet**. A internet só é usada para tarefas secundárias: cópia de segurança na nuvem, recibo e lembrete por WhatsApp e, na fase 3, emissão da NFC-e.

> Todas as telas abaixo usam dados fictícios do banco de demonstração.

## As telas

### Vendas

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/03-venda.png" alt="Lançar venda com Pix e crediário em 2 vezes">
      <br><b>Lançar venda</b><br>
      Valor, cliente e uma ou mais formas de pagamento. No crediário, as parcelas aparecem antes de confirmar.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/04-comprovante.png" alt="Comprovante da venda para impressora de 80 mm">
      <br><b>Comprovante</b><br>
      No tamanho da impressora térmica de 80 mm, com as parcelas do crediário. Também vai pelo WhatsApp.
    </td>
  </tr>
</table>

### Caixa

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/05-caixa.png" alt="Caixa do dia com valores por destino e por forma de pagamento">
      <br><b>Caixa do dia</b><br>
      Quanto deve haver na gaveta, na maquineta e na conta do CNPJ, com sangria e suprimento.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/06-fechar-caixa.png" alt="Fechamento do caixa">
      <br><b>Fechamento</b><br>
      Fecha com os valores do sistema ou conferindo cada destino. Depois do fechamento, o backup roda sozinho.
    </td>
  </tr>
</table>

### Crediário

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/07-crediario.png" alt="Painel de parcelas vencidas, de hoje e a vencer">
      <br><b>Vencimentos e lembretes</b><br>
      Parcelas vencidas, de hoje e dos próximos dias, com o lembrete pronto para o WhatsApp.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/08-clientes.png" alt="Lista de clientes com saldo e vencido">
      <br><b>Clientes</b><br>
      Busca por nome, CPF ou telefone, com o saldo devedor e o vencido de cada uma.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/09-ficha.png" alt="Ficha da cliente com as compras no crediário">
      <br><b>Ficha da cliente</b><br>
      Cada compra com as parcelas, o que já foi pago e o que falta. Inclui as fichas trazidas do papel.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/10-receber.png" alt="Receber pagamento mostrando quais parcelas o valor abate">
      <br><b>Receber pagamento</b><br>
      Antes de confirmar, mostra quais parcelas o valor abate, da que vence primeiro para a mais nova.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/11-recibo.png" alt="Recibo de pagamento">
      <br><b>Recibo</b><br>
      O que foi abatido, quanto ainda falta e o próximo vencimento.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/12-familias.png" alt="Ficha de família com o total de cada pessoa">
      <br><b>Famílias</b><br>
      Junta as fichas de quem compra junto, como mãe e filhas: cada pessoa e o total da família.
    </td>
  </tr>
</table>

### Relatórios e configurações

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/13-relatorios.png" alt="Relatório de vendas por forma de pagamento e por vendedora">
      <br><b>Relatórios</b><br>
      Vendas, movimento do caixa e contas a receber em qualquer período. O movimento sai em Excel e PDF.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/14-configuracoes.png" alt="Configurações da loja, lembretes e backup">
      <br><b>Configurações</b><br>
      Dados da loja, texto dos lembretes, prazo de troca, usuárias e situação do backup.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/15-importar.png" alt="Importação das fichas do papel por planilha">
      <br><b>Importar fichas do papel</b><br>
      Os crediários anotados em papel entram por uma planilha modelo, conferida antes de gravar.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/telas/01-login.png" alt="Tela de login">
      <br><b>Login</b><br>
      Cada usuária tem o seu acesso, e o sistema registra quem fez cada operação.
    </td>
  </tr>
</table>

## Fases

| Fase | Entrega | Situação |
| --- | --- | --- |
| **1. Caixa e crediário** | Vendas, caixa e fechamento, crediário em até 4x, devolução e crédito da cliente, vencimentos e lembretes, dashboard, importação das fichas em papel, backup | Instalação na loja em janeiro de 2027 |
| **2. Produtos e estoque** | Busca global, venda com itens, importação do XML do sistema atual, código de barras e etiquetas | Planejada |
| **3. Nota fiscal** | NFC-e por API fiscal e desligamento do sistema antigo | Planejada |

## Funcionalidades da fase 1

- **Início:** vendas do dia, calendário para consultar qualquer dia, visão do mês, comparativos e evolução das vendas
- **Vendas:** dinheiro (com troco), débito, crédito, Pix na maquineta, Pix no CNPJ e crediário, inclusive misturados numa venda só
- **Trocas e devoluções:** em dinheiro (sai da gaveta) ou como crédito no cadastro da cliente, usado na próxima compra
- **Crediário:** até 4x, recebimento em qualquer forma, abatendo da parcela mais antiga, estorno com motivo, fichas de família
- **Vencimentos:** parcelas vencidas, de hoje e a vencer, com lembrete por WhatsApp
- **Caixa:** abertura, sangria, suprimento e fechamento por destino (gaveta, maquineta, conta do CNPJ)
- **Relatórios:** vendas, movimento do caixa e contas a receber; o movimento do caixa sai em Excel e PDF
- **Backup:** automático ao fechar o caixa e ao ligar o sistema, no computador, no Google Drive e no HD externo

## Tecnologias

| Camada | Tecnologia |
| --- | --- |
| Backend | Java 21, Spring Boot 4.2 (Web MVC, Data JPA, Validation, Security, Actuator), Spring Modulith 2.2, Lombok |
| Banco de dados | PostgreSQL local, migrações com Flyway |
| Telas | React 19, Vite e TypeScript, servidas pelo próprio Spring Boot (fonte DM Sans local, sem internet) |
| Relatórios | FastExcel (planilhas) e OpenPDF |
| Impressão | Comprovante e recibo no tamanho da impressora térmica de 80 mm, pelo navegador |
| Instalação | Um único `.jar` rodando como serviço do Windows (WinSW) |

## Arquitetura

O código é organizado por assunto do negócio (package by feature):

```text
br.com.carolmoda
├── seguranca/       usuárias e login
├── vendas/          lançamento de vendas, cancelamento e devolução
├── crediario/       clientes, famílias, contas, parcelas, recebimentos e crédito
├── caixa/           abertura, sangria, suprimento e fechamento
├── notificacoes/    painel de vencimentos e lembretes
├── relatorios/      dashboard, relatórios e exportação
├── importacao/      fichas do papel por planilha
├── infra/           backup, configurações da loja, relógio e telas
└── shared/          utilitários comuns (módulo aberto a todos)
```

Dentro de cada módulo, o código é separado por camada, e as chamadas só descem:

```text
crediario/
├── controller/   endpoints REST (/api/...)
├── casodeuso/    fluxos que juntam vários services numa transação (ReceberPagamento)
├── service/      regras de uma entidade e consultas das telas   ← outros módulos podem usar
├── dto/          entrada e saída da API                         ← outros módulos podem usar
├── model/        entidades JPA
└── repository/   acesso ao banco
```

- O **controller** chama um caso de uso para gravar e uma consulta para mostrar.
- O **caso de uso** orquestra os services de um fluxo; lendo o método, dá para entender o fluxo inteiro.
- O **service de domínio** cuida de uma entidade e é o único dono do seu repositório.

O Spring Modulith garante que um módulo só use o `service` e o `dto` de outro (`ModularidadeTests`), e o `CamadasTests` garante as regras entre as camadas.

## Qualidade e testes

Toda regra de negócio tem teste de integração, contra um banco PostgreSQL de teste. Além deles, alguns testes vigiam problemas que só apareceriam na loja:

| Teste | O que garante |
| --- | --- |
| `ConcorrenciaTests` | Duas operações ao mesmo tempo (duas abas, o celular e o computador) não usam o mesmo crédito duas vezes, não devolvem além do valor e não apagam a edição da outra pessoa |
| `ConsultasPorTelaTests` | O número de consultas de cada tela não cresce com a quantidade de registros (sem N+1) |
| `TelasSemTransacaoTests` | Todas as telas abrem fora da transação de teste, como na loja |
| `RelogioUnicoTests` | Ninguém lê a hora fora do relógio único; os testes podem ir para outro dia e testar vencimento, atraso e prazo de troca |
| `BuscaPorTrechoTests` | A busca por trecho de nome, CPF e telefone tem índice |
| `ModularidadeTests` e `CamadasTests` | Os módulos e as camadas só conversam pelos caminhos permitidos |

As decisões de desempenho e de concorrência estão no guia *Relacionamentos JPA e desempenho*, com o anexo do que foi revisado antes da produção.

## Como rodar localmente

**Pré-requisitos:** JDK 21, PostgreSQL e Node.js 22 (só para as telas).

1. **Crie o usuário e os bancos** `carolmoda` e `carolmoda_teste` (uma vez só). Troque a senha dentro do script antes:

   ```bash
   psql -U postgres -f docs/banco/criar-banco.sql
   ```

2. **Crie o seu `.env`** a partir do modelo e coloque a mesma senha do passo 1:

   ```bash
   cp .env.example .env
   ```

   No Windows: `copy .env.example .env`. O `.env` fica só na sua máquina e não vai para o Git.

3. **Rode a aplicação:**

   ```bash
   ./mvnw spring-boot:run
   ```

   No Windows: `mvnw.cmd spring-boot:run`.

4. **Rode as telas** (em outro terminal), na pasta `frontend`:

   ```bash
   cd frontend
   npm install      # só na primeira vez ou quando o package.json mudar
   npm run dev
   ```

5. Acesse `http://localhost:5173`. Enquanto você mexe nas telas, o Vite atualiza o navegador sozinho
   e repassa as chamadas `/api/...` para o backend na porta 8080.

**Primeira usuária:** na primeira vez, o banco não tem nenhuma usuária. Defina `PRIMEIRA_USUARIA_NOME`, `PRIMEIRA_USUARIA_LOGIN` e `PRIMEIRA_USUARIA_SENHA` (no `.env` ou nas variáveis de ambiente) antes de subir a aplicação: ela é criada automaticamente e, depois disso, as variáveis podem ser apagadas. As demais usuárias são cadastradas pelo próprio sistema.

As tabelas são criadas pelo Flyway na primeira execução, a partir de `src/main/resources/db/migration`.

**Testes:** `./mvnw test` (no Windows, `mvnw.cmd test`) usa o banco `carolmoda_teste`, no mesmo PostgreSQL local, com a senha do `.env`. Os testes nunca usam as pastas de backup do `.env`. Para os tipos das telas: `npm run verificar`, na pasta `frontend`.

**Gerar a versão para a loja:** `./mvnw package` (no Windows, `mvnw.cmd package`) roda os testes,
gera as telas (`npm ci` + `npm run build`) e coloca tudo num único `.jar` em `target/`. Com ele, o sistema
inteiro abre em `http://localhost:8080`, sem precisar do Node na loja. Para gerar sem as telas:
`-Dfrontend.pular=true`.

## Instalação na loja

- [`docs/instalacao`](docs/instalacao/README.md): banco com usuário próprio (sem poderes de administrador), ajustes do PostgreSQL para 8 GB, serviço do Windows e verificação mensal
- [`docs/backup`](docs/backup/README.md): as três cópias do backup e como restaurar

O passo a passo completo está no guia *Instalação do Sistema Carol Moda na loja* (Claude Docs).

## Telas (frontend)

```text
frontend/src
├── api/          chamadas ao backend (cliente.ts cuida do CSRF, da sessão expirada e dos erros)
├── sessao/       quem está logada (SessaoProvider / useSessao)
├── componentes/  peças comuns: Menu, Layout, Cabecalho, Recibo80mm
├── paginas/      uma tela por arquivo (Inicio, LancarVenda, Caixa, ...)
├── estilos/      cores e classes do protótipo (base.css)
└── assets/       logo
```

Visual e ícones seguem o protótipo das telas da fase 1 (ícones [Lucide](https://lucide.dev/icons/)).

## Regras importantes

- Dinheiro usa `BigDecimal` no Java e `NUMERIC(12,2)` no banco
- Datas no fuso da loja (`America/Sao_Paulo`), sempre pelo relógio único do sistema
- Movimentos de caixa e de crediário nunca são editados nem apagados: correção é um novo lançamento
- Toda operação registra a usuária que a fez
- Senhas, `.env` e backups nunca vão para o repositório

## Documentação

- Levantamento de requisitos
- Arquitetura
- Plano de fases
- Protótipo de telas
- Guia de instalação e manutenção
- Relacionamentos JPA e desempenho (com o anexo de revisão antes da produção)

---

<p align="center">
  Desenvolvido por Victoria para a loja By Carol, Aracaju/SE
</p>
