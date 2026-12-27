# CLAUDE.md — Sistema Carol Moda (carolmoda-gestao)

Sistema de caixa, crediário, vendas e (nas fases seguintes) estoque e NFC-e de uma loja de roupas
de pequeno porte em Aracaju/SE. Roda **num único computador Windows da loja, sem depender de internet**.
Toda a comunicação com a usuária é em **português do Brasil**: código de domínio, mensagens, commits e PRs.

## Fase atual

**Fase 1 — Caixa e crediário**, meta de uso na loja em janeiro de 2027. Entra: login, clientes,
lançamento de vendas sem itens, caixa e fechamento por destino, crediário (até 4x), devolução
(em dinheiro ou crédito no cadastro da cliente, sem cartão impresso), vencimentos e lembretes, dashboard de vendas, cadastro dos crediários em papel, backup.
Fica para depois: estoque, produtos, código de barras, importação XML, NFC-e.

## Stack

- Java 21, Spring Boot 4.2 (webmvc, data-jpa, validation, security, actuator), Spring Modulith 2.2
- PostgreSQL local; tabelas **só** pelo Flyway (`src/main/resources/db/migration`), `ddl-auto: validate`
- Frontend em `frontend/`: React 19 + Vite + TypeScript + react-router + lucide-react, fonte DM Sans local
  (`@fontsource`, a loja pode estar sem internet). O build vai para `target/classes/static` e o Spring serve
  as telas (`infra.config.ConfiguracaoDasTelas`, que devolve o `index.html` para endereços de tela).
  O `./mvnw package` roda `npm ci` + `npm run build`; o `./mvnw test` não precisa do Node.
- Configuração por variáveis de ambiente ou `.env` (ver `.env.example`); nunca credenciais no código

## Estrutura

Pacote base `br.com.carolmoda`, organizado **por módulo de negócio** (package by feature):
`seguranca`, `vendas`, `crediario`, `caixa`, `notificacoes`, `relatorios`, `importacao`, `infra`, `shared`.

Dentro de cada módulo, o código é separado por camada:

| Subpacote | O que fica | Visível para outros módulos? |
|---|---|---|
| `controller` | controllers REST, sob `/api/...` | não |
| `casodeuso` | fluxos que juntam vários services numa transação (`RegistrarVenda`, `ReceberPagamento`) | não |
| `service` | services de domínio (regras de uma entidade) e consultas de leitura (`Consulta...`) | **sim** (`@NamedInterface("service")`) |
| `dto` | records de entrada e saída da API | **sim** (`@NamedInterface("dto")`) |
| `model` | entidades JPA e enums do domínio | não |
| `repository` | repositórios Spring Data | não |
| `config` | configuração do módulo (ex.: Spring Security) | não |

- Outro módulo só pode usar `service` e `dto`. O `ModularidadeTests` (Spring Modulith) quebra se
  alguém importar `model`, `repository`, `controller` ou `config` de outro módulo.
- Ao criar `service` ou `dto` num módulo novo, adicionar o `package-info.java` com `@NamedInterface`.
- Records de requisição ficam em `dto`, não aninhados no controller.
- **Quem fala com quem** (de cima para baixo, nunca na horizontal):
  - `controller` chama casos de uso (para gravar) e consultas (para mostrar).
  - **Caso de uso** (`casodeuso`, método `executar`, `@Transactional`): orquestra os services de domínio de um
    fluxo. Lendo o método, dá para entender o fluxo inteiro. Não usa repositório.
  - **Service de domínio** (`ClienteService`, `CrediarioService`, `VendaService`...): regras de uma entidade e
    **único dono do seu repositório**. Não chama outro service de domínio; quando parece precisar, há um caso de
    uso escondido. Oferece métodos em lote e por uso (`porIds`, `situacoes`, `exigirAtiva`).
  - **Consulta** (`ConsultaDeVendas`, `ConsultaDoCrediario`, `ConsultaDeClientes`, `*NoCaixa`): só leitura
    (`@Transactional(readOnly = true)`), pode ler os repositórios do próprio módulo direto para montar uma tela em
    poucas consultas e pede a outros services o que for de outro domínio. Nunca grava.
  - O que outro módulo chama fica em `service` (ex.: `ImportacaoDoCrediario`, chamado pela importação).
- `shared` é módulo aberto (todos usam): `shared.dto` (`Pagina`, `ErroApi`), `shared.exception`
  (exceções de negócio e `TratadorDeErros`), `shared.util` (`Texto`, `Dinheiro`, `Datas`, `WhatsApp`).

## Regras de código

- **Dinheiro:** `BigDecimal` com escala 2 no Java e `NUMERIC(12,2)` no banco. Nunca `double`/`float`.
- **Datas:** `LocalDate`/`LocalDateTime` no fuso da loja (`Datas.FUSO_DA_LOJA`, `America/Sao_Paulo`). A hora vem
  **só** do `Clock` injetado (`LocalDate.now(relogio)`); entidades recebem `LocalDateTime agora` de quem as chama.
  O `RelogioUnicoTests` quebra com um `now()` solto. Nos testes, o `RelogioDeTeste` vai para outra data
  (`relogio.irPara(...)`, `avancarDias(n)`) para testar vencimento, atraso e prazo sem mexer no banco.
- **Movimentos de caixa e de crediário nunca são editados nem apagados**; correção é um novo lançamento.
- **Migrações:** nunca alterar uma migração já aplicada; sempre criar a próxima `V{n}__descricao.sql`.
  Nomes de tabelas e colunas em português, `snake_case`, singular (`usuario`, `parcela`).
- **Lombok é o padrão do projeto** (configurado em `lombok.config`):
  - Entidades: `@Getter` + `@NoArgsConstructor(access = AccessLevel.PROTECTED)`; o estado muda só por
    construtores e métodos de domínio que garantem as regras. **Nunca** `@Data`, `@Setter`,
    `@EqualsAndHashCode` ou `@ToString` em entidades (quebram o JPA ou expõem o estado).
  - Beans do Spring (services, controllers, componentes): campos `private final` + `@RequiredArgsConstructor`.
    Valores de configuração com `@Value` no próprio campo final (o `lombok.config` copia para o construtor).
  - Log: `@Slf4j` (nada de `LoggerFactory.getLogger`).
  - DTOs de entrada e saída continuam como `record` (já são imutáveis e enxutos, sem precisar de Lombok).
- **Validação:** Bean Validation nos DTOs de entrada; regras de negócio lançam `RegraDeNegocioException`
  (vira HTTP 422) ou `RecursoNaoEncontradoException` (HTTP 404). Mensagens em português, para a usuária ler.
- **Segurança:** perfil único (todas as usuárias são donas e têm acesso total). Login por sessão,
  senha com BCrypt, CSRF no padrão SPA (cookie `XSRF-TOKEN` + cabeçalho `X-XSRF-TOKEN`).
  Toda operação deve registrar a usuária que a fez.
- **Consultas (JPA):** relacionamentos entre agregados são só pelo id (`Long clienteId`), sem `@ManyToOne` para
  outro módulo. Coleções sempre LAZY (os padrões EAGER do JPA não entram) e `open-in-view` desligado.
  Nada de consulta dentro de laço: quem monta uma lista busca o que falta em lote (`findBy...In(ids)`, mapas por id)
  e o service oferece a versão em lote (`situacoes(clientes)`, `contasDasVendas(ids)`). Telas de leitura usam
  `@Transactional(readOnly = true)`. Toda coluna usada em filtro ou busca tem índice na migração;
  busca por trecho (`LIKE '%texto%'`) usa índice GIN do `pg_trgm` (`gin_trgm_ops`), como na `V16`.
  O `ConsultasPorTelaTests` quebra se o número de consultas de uma tela crescer com a quantidade de registros:
  tela nova com lista ganha um teste lá.
- **Operações ao mesmo tempo** (duas abas, o celular e o computador):
  - Todo caso de uso que mexe com dinheiro começa com `caixa.travarSessaoAberta()` (ou `exigirSessaoAberta()`),
    **antes** de conferir saldo, crédito, gaveta ou dívida: a segunda operação espera a primeira e confere já com o
    resultado dela. Cancelamento e devolução também travam a venda (`vendas.travar(id)`). Ordem das travas,
    sempre: sessão do caixa → venda. Nunca o contrário, para não haver impasse.
  - Cadastros editados por formulário (cliente, família, configuração, usuária) têm `@Version`. A tela manda de
    volta a `versao` que carregou; versão velha vira HTTP 409 (`ConflitoDeEdicaoException`), sem gravar.
  - O `ConcorrenciaTests` solta duas requisições juntas, várias vezes, sem transação de teste; regra nova de dinheiro
    ganha uma disputa lá.
- **Memória:** o computador da loja tem 8 GB. Evitar dependências pesadas; pool de conexões pequeno.

## Telas (frontend)

- Uma tela por arquivo em `frontend/src/paginas`, seguindo o protótipo da fase 1 (cores em `estilos/base.css`).
- Chamadas ao backend sempre por `api/cliente.ts` (CSRF, 401 e `ErroDaApi` com a mensagem em português).
- Tipos de resposta em TypeScript iguais aos records `dto` do backend.
- Antes do PR: `npm run verificar` (tipos) além do `./mvnw test`.

## Testes

- `./mvnw test` (Windows: `.\mvnw.cmd test`). Usam o banco `carolmoda_teste` no PostgreSQL local
  (perfil `test`); usuário e senha vêm de `DB_USER`/`DB_PASSWORD`.
- Testes de integração com `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")`
  e `@Transactional` para desfazer os dados ao final de cada teste.
- Toda regra de negócio nova vem com teste. Não há Docker/Testcontainers neste projeto.

## Git e PRs

- Uma branch por entrega (`feat/...`, `fix/...`, `chore/...`, `docs/...`), PR pequeno para revisão.
- Commits em português no padrão `tipo: descrição` (ex.: `feat: cadastro de clientes`).
- Rodar `./mvnw test` antes de abrir o PR.

## Documentação de referência (fora do repositório)

Levantamento de requisitos (RF/RN numerados), Arquitetura e Plano de Fases estão em Claude Docs;
os números RFxx/RNxx citados nos `package-info.java` e nos PRs vêm desses documentos.
