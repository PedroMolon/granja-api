# GranjaApi

API de gestão avícola para uma granja de poedeiras. O MVP controla o crescimento dos lotes comparando o peso real com o manual da raça (standard) semana a semana. O controle financeiro vem depois.

**Antes de qualquer trabalho de domínio, leia `docs/design-modelo-crescimento.md`.** A ordem das mudanças está em `docs/roadmap.md`.

## Stack
- Java 21, Spring Boot 4.2.x, Maven (use sempre `./mvnw`)
- Postgres 16 via `docker compose` (variáveis `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` no `.env`, que nunca é commitado)
- Flyway (o esquema pertence ao Flyway; `ddl-auto: validate`), Spring Data JPA, Lombok, MapStruct
- Testes: JUnit 5 + Testcontainers (Postgres)

## Comandos
- `docker compose up -d` sobe o banco local
- `./mvnw spring-boot:run` sobe a aplicação
- `./mvnw test` roda os testes (precisa de Docker)
- `./mvnw -B verify` é o que o CI roda

## Fluxo de trabalho (obrigatório)
1. **Uma mudança pequena por branch, uma branch por PR.** Nome: `tipo/descricao-curta` (`feat`, `fix`, `chore`, `docs`, `test`, `refactor`). Nunca commitar direto na `main`.
2. **Não misturar assuntos.** Se, no meio da tarefa, aparecer outra coisa para arrumar, anote e proponha outra branch; não resolva junto.
3. **Testes primeiro quando houver regra de negócio:** escrever o teste, ver falhar, implementar, ver passar.
4. **Antes de commitar:** rodar `./mvnw test` e só seguir com tudo verde. Mostrar o resultado.
5. **Commits pequenos**, mensagem no formato `tipo: descrição`, com o **tipo em inglês** (`feat`, `fix`, `chore`, `docs`, `test`, `refactor`) e a **descrição em português**. Ex.: `feat: adiciona parser de CSV de standard`.
6. **PR com descrição** nas seções: *O que mudou*, *Por quê*, *Como testar*, *Fora do escopo*.
7. Parar e perguntar quando algo for ambíguo. Não inventar decisões de negócio: os itens em aberto estão na seção 9 do design.
8. Cada PR marca o seu próprio item como concluído em `docs/roadmap.md`, na mesma PR.

## Convenções
- Pacotes por funcionalidade sob `com.pedromolon.granjaapi`: `empresa`, `standard`, `lote`, `pesagem`, `mortalidade` e `comum` (exceções e infraestrutura compartilhada). Subpacotes: `lote.calculo` e `standard.importacao`.
- Migrations: `V<N>__descricao.sql`. **Nunca editar uma migration já mergeada**; criar a próxima versão.
- O relatório semanal do lote é **calculado** (`CalculoLote`, classe pura, sem Spring/JPA), não gravado em tabela.
- Entidades JPA com Lombok; mappers com MapStruct; DTOs separados das entidades.
- Regras de negócio violadas lançam `RegraDeNegocioException`. O `TratadorDeErros` (em `comum`) traduz as exceções em `ProblemDetail`: regra de negócio vira 422 e erro inesperado vira 500 sem expor a mensagem; recurso inexistente lança `RecursoNaoEncontradoException` e vira 404.
- Testes com sufixo `Tests` (ou `Test`) para o `./mvnw test` pegá-los. Testcontainers usa a mesma imagem do compose (`postgres:16-alpine`).
- Unidade de peso: gramas (`NUMERIC(8,2)`). Percentuais com 2 casas, `HALF_UP`.
- Views do Vaadin ficam em `ui`, chamam os services (nunca os repositories) e recebem DTOs; texto da interface em português; erros de regra de negócio viram notificação na tela. A interface é servida em `/ui/` (`vaadin.url-mapping`), para não capturar as rotas da API.
- Lotes nunca são apagados.
- Cada PR de migration atualiza o `EsquemaTests` com a lista completa de tabelas.
- Data e hora vêm de um `Clock` injetado, fuso `America/Sao_Paulo`; nada de `LocalDate.now()` solto em service.
- Com `open-in-view` desativado, converta entidade em DTO dentro do service `@Transactional`, nunca no controller.
- Regra que depende do estado do lote (mortalidade acumulada, lote finalizado) lê o lote com `@Lock(PESSIMISTIC_WRITE)` na mesma transação.
- Teste de integração que commita dados (sem `@Transactional`) limpa as tabelas no `@BeforeEach` e no `@AfterEach`; use `BancoDeTestes.limpar(jdbc)`.
