<p align="center">
  <img src="docs/assets/logo.png" alt="Logo By Carol" width="160">
</p>

<h1 align="center">Sistema Carol Moda</h1>

<p align="center">
  Gestão de caixa, crediário, estoque e vendas para uma loja de moda de pequeno porte.
</p>

<p align="center">
  <img alt="Java" src="https://img.shields.io/badge/Java-21%2B-5A4424">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-4-2E6A50">
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-local-4A3F33">
  <img alt="Status" src="https://img.shields.io/badge/status-fase%201%20em%20desenvolvimento-B8956A">
</p>

---

## Sobre o projeto

A loja vende roupa feminina e infantil, calçados, bolsas, mochilas e acessórios, e hoje controla o caixa e o crediário em papel. Este sistema substitui esse controle manual e, aos poucos, também o sistema atual da loja.

O sistema roda **no próprio computador do balcão e funciona sem internet**. A internet só é usada para tarefas secundárias: cópia de segurança na nuvem, recibo por WhatsApp e, na fase 3, emissão da NFC-e.

## Fases

| Fase | Entrega | Situação |
| --- | --- | --- |
| **1. Caixa e crediário** | Lançamento de vendas, crediário em até 4x, painel de vencimentos, fechamento do caixa, dashboard de vendas | Em desenvolvimento |
| **2. Produtos e estoque** | Busca global, venda com itens, importação do XML do sistema atual, código de barras e etiquetas | Planejada |
| **3. Nota fiscal** | NFC-e por API fiscal e desligamento do sistema antigo | Planejada |

## Funcionalidades da fase 1

- **Dashboard:** vendas do dia, calendário para consultar qualquer dia, visão do mês, comparativos e evolução das vendas
- **Vendas:** lançamento com valor e forma de pagamento (dinheiro, débito, crédito, Pix na maquineta, Pix no CNPJ, crediário), pagamento misto e troco
- **Crediário:** contas em até 4x, recebimento em qualquer forma, devolução em dinheiro ou crédito no cadastro da cliente, importação das fichas em papel
- **Notificações:** parcelas vencidas, vencendo hoje e a vencer, com lembrete por WhatsApp
- **Caixa:** abertura, sangria, suprimento e fechamento com os valores do sistema ou conferido por destino (gaveta, maquineta, conta bancária)
- **Backup:** cópia diária automática no computador e na nuvem

## Tecnologias

| Camada | Tecnologia |
| --- | --- |
| Backend | Java 21+, Spring Boot 4 (Web, Data JPA, Validation, Security, Actuator) |
| Banco de dados | PostgreSQL local, migrações com Flyway |
| Frontend | React com Vite e TypeScript, servido pelo próprio Spring Boot |
| Testes | JUnit 5, banco de testes local e Spring Modulith |
| Impressão | ESC/POS para impressora térmica |
| Instalação | `jpackage` + WinSW (serviço do Windows) |

## Estrutura de pacotes

O código é organizado por assunto do negócio (package by feature):

```text
br.com.carolmoda
├── seguranca/       usuárias e login
├── vendas/          lançamento de vendas e pagamentos
├── crediario/       clientes, contas, parcelas e recebimentos
├── caixa/           abertura, sangria, suprimento e fechamento
├── notificacoes/    painel de vencimentos e lembretes
├── relatorios/      dashboard e relatórios
├── importacao/      migração dos dados existentes
├── infra/           backup, impressão, WhatsApp e tarefas pendentes
└── shared/          utilitários comuns (módulo aberto a todos)
```

Dentro de cada módulo, o código é separado por camada:

```text
crediario/
├── controller/   endpoints REST (/api/clientes)
├── service/      regras de negócio          ← outros módulos podem usar
├── dto/          entrada e saída da API      ← outros módulos podem usar
├── model/        entidades JPA
└── repository/   acesso ao banco
```

O Spring Modulith garante que um módulo só use o `service` e o `dto` de outro (teste `ModularidadeTests`).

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

**Testes:** `./mvnw test` (no Windows, `mvnw.cmd test`). O teste que sobe a aplicação inteira usa o banco `carolmoda_teste`, no mesmo PostgreSQL local, com a senha do `.env`.

**Gerar a versão para a loja:** `./mvnw package` (no Windows, `mvnw.cmd package`) roda os testes,
gera as telas (`npm ci` + `npm run build`) e coloca tudo num único `.jar` em `target/`. Com ele, o sistema
inteiro abre em `http://localhost:8080`, sem precisar do Node na loja. Para gerar sem as telas:
`-Dfrontend.pular=true`.

## Telas (frontend)

```text
frontend/src
├── api/          chamadas ao backend (cliente.ts cuida do CSRF, da sessão expirada e dos erros)
├── sessao/       quem está logada (SessaoProvider / useSessao)
├── componentes/  peças comuns: Menu, Layout, Cabecalho
├── paginas/      uma tela por arquivo (Login, Caixa, ...)
├── estilos/      cores e classes do protótipo (base.css)
└── assets/       logo
```

Visual e ícones seguem o protótipo das telas da fase 1 (ícones [Lucide](https://lucide.dev/icons/)).
Para conferir os tipos sem gerar nada: `npm run verificar`.

## Regras importantes

- Valores em dinheiro usam `BigDecimal` no Java e `NUMERIC(12,2)` no banco
- Datas no fuso `America/Sao_Paulo`
- Movimentos de estoque e de caixa nunca são editados ou apagados: correções viram lançamentos de ajuste
- Senhas e credenciais nunca vão para o repositório

## Documentação

- Levantamento de requisitos
- Arquitetura
- Plano de fases
- Protótipo de telas

---

<p align="center">
  Desenvolvido por Victoria para a loja By Carol, Aracaju/SE
</p>
