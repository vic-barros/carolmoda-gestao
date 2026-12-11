# CLAUDE.md — Sistema Carol Moda (carolmoda-gestao)

Sistema de caixa, crediário, vendas e (nas fases seguintes) estoque e NFC-e de uma loja de roupas
de pequeno porte em Aracaju/SE. Roda **num único computador Windows da loja, sem depender de internet**.
Toda a comunicação com a usuária é em **português do Brasil**: código de domínio, mensagens, commits e PRs.

## Fase atual

**Fase 1 — Caixa e crediário**, meta de uso na loja em janeiro de 2027. Entra: login, clientes,
lançamento de vendas sem itens, caixa e fechamento por destino, crediário (até 4x), devolução e
cartão de troca, vencimentos e lembretes, dashboard de vendas, cadastro dos crediários em papel, backup.
Fica para depois: estoque, produtos, código de barras, importação XML, NFC-e.

## Stack

- Java 21, Spring Boot 4.2 (webmvc, data-jpa, validation, security, actuator), Spring Modulith 2.2
- PostgreSQL local; tabelas **só** pelo Flyway (`src/main/resources/db/migration`), `ddl-auto: validate`
- Frontend futuro: React + Vite + TypeScript, servido pelo próprio Spring Boot
- Configuração por variáveis de ambiente ou `.env` (ver `.env.example`); nunca credenciais no código

## Estrutura

Pacote base `br.com.carolmoda`, organizado **por módulo de negócio** (package by feature):
`seguranca`, `vendas`, `crediario`, `caixa`, `notificacoes`, `relatorios`, `importacao`, `infra`, `shared`.

- O pacote principal de cada módulo é a sua API pública (services, DTOs e eventos que outros módulos usam).
- Subpacotes (`internal`, `web`, etc.) são internos e **não podem** ser usados por outro módulo.
  O `ModularidadeTests` (Spring Modulith) quebra se isso acontecer.
- `shared` é módulo aberto: tipos e utilitários comuns (erros da API, `Dinheiro`, etc.).
- Controllers REST ficam em `<modulo>.web`, sob `/api/...`.

## Regras de código

- **Dinheiro:** `BigDecimal` com escala 2 no Java e `NUMERIC(12,2)` no banco. Nunca `double`/`float`.
- **Datas:** `LocalDate`/`LocalDateTime` no fuso `America/Sao_Paulo` (já configurado na aplicação).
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
- **Memória:** o computador da loja tem 8 GB. Evitar dependências pesadas; pool de conexões pequeno.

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
