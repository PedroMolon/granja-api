# Roadmap em PRs pequenas

Cada item é uma branch e uma PR. Cada PR marca o seu próprio item como concluído. A ordem pode mudar, mas cada PR continua com um assunto só.

## Base
- [x] `docs/claude-md-e-design`: `CLAUDE.md`, design, roadmap e CSV de exemplo (esta PR)
- [x] `chore/ci`: workflow do GitHub Actions (Java 21, cache do Maven, `./mvnw -B verify`)
- [x] `chore/config-local`: .env.example e remoção do baseline-on-migrate
- [x] Regra da `main` no GitHub: exigir PR e CI verde (configuração, sem código)
- [x] `fix/datasource-defaults`: dispensado, o CI passou sem ele
- [x] `chore/open-in-view-false`: desativa o open-in-view do JPA
- [x] `chore/compose-e-config`: compose só no localhost, defaults do datasource e .gitignore
- [x] `test/limpeza-compartilhada`: `BancoDeTestes.limpar` centraliza a limpeza dos testes de integração
- [x] `docs/readme-e-roteiro`: README com roteiro de uso verificado

## Banco e entidades (migrations em partes)
- [x] `feat/modelo-empresa-standard-metrica`: V1 com `tb_empresa`, `tb_standard`, `tb_metrica` (colunas opcionais de energia e consumo) + entidades, repositories e testes
- [x] `feat/modelo-lote`: V2 com `tb_lote` + entidade, repository e testes
- [x] `feat/modelo-pesagem-mortalidade`: V3 com `tb_pesagem` e `tb_mortalidade` + entidades, repositories e testes
- [x] `feat/endurece-standard-no-banco`: V4 com nome do standard único sem diferenciar maiúsculas e tolerância de no máximo 100
- [x] `feat/endurece-empresa-no-banco`: V5 com nome da empresa único sem diferenciar maiúsculas e não vazio

## Regras e API
- [x] `feat/calculo-lote`: `CalculoLote` puro, só testes unitários
- [x] `feat/importador-csv-parser`: parser puro do CSV de standard
- [x] `feat/importador-standard-service`: service que grava o standard e substitui as métricas de forma atômica (cria RegraDeNegocioException)
- [x] `fix/csv-limite-semanas`: limite de 200 semanas no parser de CSV
- [x] `feat/erros-globais`: @RestControllerAdvice que traduz RegraDeNegocioException e CsvInvalidoException em respostas HTTP
- [x] `chore/mapstruct-binding`: lombok-mapstruct-binding e configuração do MapStruct (componentModel spring, unmappedTargetPolicy ERROR)
- [x] `feat/empresa-criar-listar`: cadastro e listagem de empresas (primeiro controller, DTOs e mapper)
- [x] `feat/importador-standard-endpoint`: controller multipart que chama o service (o teste deve conferir que upload acima do limite do multipart devolve 413 em `application/problem+json`, e não 500; definir o limite do multipart de forma explícita no `application.yaml`)
- [x] `feat/recurso-nao-encontrado`: `RecursoNaoEncontradoException` (404 no `TratadorDeErros`) para empresa, standard e lote inexistentes
- [x] `feat/lote-criar-listar`: criar, listar e consultar lotes (código normalizado com `strip`, sem controle, único sem diferenciar maiúsculas; `Clock` como bean)
- [x] `feat/lote-finalizar` (finalizar usa lock pessimista no lote; data entre o alojamento e hoje; sem data usa hoje; lote já finalizado é rejeitado)
- [x] `feat/pesagens` (rejeitar data anterior ao alojamento, futura ou posterior à `data_finalizacao`; lote finalizado bloqueia; ler o lote com lock pessimista)
- [x] `feat/mortalidade` (rejeitar data anterior ao alojamento, futura ou posterior à `data_finalizacao`; lote finalizado bloqueia; ler o lote com lock pessimista; acumulado não passa da quantidade inicial)
- [x] `feat/relatorio-semanal` (campo `emAndamento` calculado no service: semana igual à da referência em lote ativo) (DTOs montados dentro do service; precisa de `MetricaRepository.findByStandardIdOrderBySemana`; referência = hoje para lote ativo e `data_finalizacao` para finalizado)

## Tela e entrega
- [x] `chore/vaadin-base`: Vaadin 25 com layout e rota inicial em `/ui/`
- [x] `feat/standard-listar`: `StandardService.listar()` e `GET /standards` (necessário para a tela de lotes)
- [x] `feat/tela-lotes` (listar e criar lote)
- [x] `feat/tela-lote-relatorio` (tabela, gráfico SVG gerado no servidor e finalizar)
- [x] `fix/tela-ajustes-relatorio` (cabeçalho da mortalidade, data obrigatória na finalização e título da aba)
- [x] `feat/tela-pesagens-mortalidade`
- [x] `feat/login` (um admin lido do ambiente; obrigatório antes de publicar; mapear `AccessDeniedException` e `AuthenticationException` no `TratadorDeErros`, que hoje cairiam no 500 se lançadas dentro de um controller)
- [x] `fix/csrf-api`: a API recusa escrita vinda de outra origem
- [x] `fix/tela-amostra-invalida`: amostra ilegível não é mais gravada como vazia
- [x] `fix/erros-de-gravacao`: cadastro simultâneo e caractere nulo viram 422 em vez de 500
- [x] `refactor/mapeamentos-mapstruct`: relatório e métricas passam a usar MapStruct
- [x] `feat/lote-corrigir`: `PUT /lotes/{id}` corrige o cadastro de um lote ativo
- [x] `feat/tela-lote-corrigir`: editar o lote pela tela
- [x] `docs/design-atualizado`: design sem `tb_user` e com as regras de correção atuais
- [x] `fix/credenciais-e-bind`: recusa a senha do `.env.example` ou curta e escuta só em `127.0.0.1` por padrão
- [x] `fix/carregamento-env`: o `.env` passa a ser lido pelo `spring.config.import`, sem o dotenv-java
- [x] `chore/ci-build-producao`: o CI passa a rodar o build de produção (`-Pproduction`)
- [x] `chore/dependabot`: atualização semanal de dependências (Maven, Actions e Compose)
- [ ] `chore/deploy` (Dockerfile, compose de produção e backup do banco)

## Depois do MVP
- Tela de empresa e de importação de standard (por enquanto, pelo roteiro do README).
- Lançar consumo real de ração; alerta de troca de ração por peso.
- Financeiro.
- Bloqueio por tentativas de login e troca de senha.
