# GranjaApi

API de gestão avícola para uma granja de poedeiras. Ela controla o crescimento dos lotes comparando, semana a semana, o peso real das aves com o manual da raça (o *standard*).

Cada standard é importado de um CSV com o peso esperado e a faixa de cada semana. Com as pesagens e a mortalidade lançadas, o relatório do lote mostra real × esperado, a diferença em gramas e em %, o status (abaixo, dentro ou acima da faixa) e as aves vivas.

Este é o MVP de controle de crescimento. Ele expõe a API e uma interface web em construção em `http://localhost:8080/ui/`, que lista, cadastra e corrige lotes, mostra o relatório de cada um e permite lançar e excluir pesagens e mortalidade. A interface e a API exigem o login de um único administrador; o controle financeiro fica para depois.

## Stack

- Java 21 e Spring Boot 4.2.0 (Web MVC, Data JPA, Flyway, Security), com Maven Wrapper
- PostgreSQL 16 (Docker Compose), com o esquema versionado pelo Flyway
- Lombok e MapStruct
- JUnit 5 e Testcontainers

## Como rodar

Pré-requisitos: JDK 21 e Docker com Compose v2. O roteiro abaixo também usa `curl`, `jq` e o `date` do GNU.

Crie o `.env` a partir do exemplo (só na primeira vez) e troque as senhas. Ele não é commitado.

```sh
cp -n .env.example .env
```

A aplicação lê o `.env` como um arquivo `.properties`: escreva os valores sem aspas, sem acentos e sem barra invertida. Uma variável de ambiente com o mesmo nome tem prioridade sobre o arquivo.

| Variável | Para que serve |
|---|---|
| `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | Banco de dados |
| `ADMIN_USUARIO`, `ADMIN_SENHA` | O único usuário da interface e da API. A aplicação não sobe sem as duas. A senha precisa ter pelo menos 12 caracteres, até 72 bytes, e não pode ser a do `.env.example` |
| `SERVER_ADDRESS` | Opcional. Endereço em que a aplicação escuta; o padrão é `127.0.0.1` (só a própria máquina) |

Se o seu `.env` é anterior ao login, acrescente `ADMIN_USUARIO` e `ADMIN_SENHA` nele. Se a senha atual for curta ou a do exemplo, troque-a.

Suba o banco e a aplicação, a partir da raiz do projeto:

```sh
docker compose up -d
./mvnw spring-boot:run
```

A primeira execução demora mais, porque o Maven baixa as dependências. A interface usa o pacote de frontend que já vem pronto no Vaadin, sem precisar instalar o Node.

A API responde em `http://localhost:8080`, só para a própria máquina (para aceitar outras, defina `SERVER_ADDRESS=0.0.0.0`), e exige HTTP Basic (`curl -u usuario:senha`); a interface pede o mesmo usuário numa tela de login. Como a senha trafega sem criptografia em HTTP, fora da própria máquina use somente HTTPS. Para parar o banco sem perder os dados, use `docker compose stop`.

## Como testar

```sh
./mvnw -B verify
```

O Docker precisa estar rodando, porque os testes de integração sobem um Postgres com Testcontainers. O CI (GitHub Actions, job `build`) roda esse mesmo comando em toda PR e em todo push na `main`.

## Roteiro de uso

Com a aplicação no ar e o banco vazio, rode os blocos em ordem, no mesmo terminal e na raiz do projeto. Num banco que já tem esses dados, os cadastros repetidos de empresa e de lote são recusados com 422. As datas são relativas a hoje, e as das respostas são só exemplo.

### 1. Cadastrar a empresa

```sh
API=http://localhost:8080
AUTH='admin:sua-senha'   # troque pelo ADMIN_USUARIO:ADMIN_SENHA do seu .env
EMPRESA_ID=$(curl -s -u "$AUTH" -X POST $API/empresas \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Lohmann"}' | tee -a /dev/stderr | jq .id)
```

```json
{"id":1,"nome":"Lohmann"}
```

### 2. Importar o standard

Sem `toleranciaPercentual`: o CSV de exemplo já traz o peso mínimo e o máximo.

```sh
STANDARD_ID=$(curl -s -u "$AUTH" -X POST $API/empresas/$EMPRESA_ID/standards/importacao \
  -F nome=Brown-Lite \
  -F arquivo=@docs/exemplos/lohmann_brown_lite_standard.csv | tee -a /dev/stderr | jq .standardId)
```

```json
{"standardId":1,"nome":"Brown-Lite","semanas":95,"criado":true}
```

### 3. Alojar um lote (há 24 dias)

```sh
LOTE_ID=$(curl -s -u "$AUTH" -X POST $API/lotes \
  -H 'Content-Type: application/json' \
  -d '{"standardId":'$STANDARD_ID',"codigo":"L-001","dataAlojamento":"'$(date -d '24 days ago' +%F)'",
       "quantidadeInicial":1000,"galpao":"Galpão 1","origem":"Incubatório exemplo"}' | tee -a /dev/stderr | jq .id)
```

```json
{"id":1,"standardNome":"Brown-Lite","codigo":"L-001","dataAlojamento":"2026-11-14","quantidadeInicial":1000,"status":"ATIVO"}
```

### 4. Lançar pesagens

Três semanas diferentes. `tamanhoAmostra` é opcional.

```sh
curl -s -u "$AUTH" -X POST $API/lotes/$LOTE_ID/pesagens -H 'Content-Type: application/json' \
  -d '{"data":"'$(date -d '18 days ago' +%F)'","pesoMedioG":76,"tamanhoAmostra":50}'
curl -s -u "$AUTH" -X POST $API/lotes/$LOTE_ID/pesagens -H 'Content-Type: application/json' \
  -d '{"data":"'$(date -d '11 days ago' +%F)'","pesoMedioG":118}'
curl -s -u "$AUTH" -X POST $API/lotes/$LOTE_ID/pesagens -H 'Content-Type: application/json' \
  -d '{"data":"'$(date -d '4 days ago' +%F)'","pesoMedioG":200,"tamanhoAmostra":50}'
```

Resposta da segunda:

```json
{"id":2,"loteId":1,"data":"2026-11-27","pesoMedioG":118.00,"tamanhoAmostra":null,"observacao":null}
```

### 5. Lançar mortalidade

```sh
curl -s -u "$AUTH" -X POST $API/lotes/$LOTE_ID/mortalidades -H 'Content-Type: application/json' \
  -d '{"data":"'$(date -d '20 days ago' +%F)'","quantidade":5,"motivo":"refugo"}'
curl -s -u "$AUTH" -X POST $API/lotes/$LOTE_ID/mortalidades -H 'Content-Type: application/json' \
  -d '{"data":"'$(date -d '6 days ago' +%F)'","quantidade":3}'
```

```json
{"id":1,"loteId":1,"data":"2026-11-18","quantidade":5,"motivo":"refugo"}
```

### 6. Ver o relatório

```sh
curl -s -u "$AUTH" $API/lotes/$LOTE_ID/relatorio | jq
```

Resumo (o cabeçalho e cada semana têm mais campos):

```json
{
  "codigo": "L-001", "status": "ATIVO", "dataReferencia": "2026-12-08",
  "semanas": [
    {"semana":1,"pesoRealG":76.00,"pesoEsperadoG":75.00,"diferencaPercentual":1.33,"status":"DENTRO","avesVivas":995},
    {"semana":2,"pesoRealG":118.00,"pesoEsperadoG":125.00,"diferencaPercentual":-5.60,"status":"ABAIXO","avesVivas":995},
    {"semana":3,"pesoRealG":200.00,"pesoEsperadoG":190.00,"diferencaPercentual":5.26,"status":"ACIMA","avesVivas":992},
    {"semana":4,"pesoRealG":null,"pesoEsperadoG":270.00,"status":"SEM_PESAGEM","avesVivas":992,"emAndamento":true}
  ]
}
```

### 7. Finalizar o lote

Sem corpo, a data de finalização é hoje.

```sh
curl -s -u "$AUTH" -X POST $API/lotes/$LOTE_ID/finalizacao
curl -s -u "$AUTH" $API/lotes/$LOTE_ID/relatorio | jq
```

No novo relatório, `status` é `FINALIZADO`, `dataFinalizacao` está preenchida e nenhuma semana fica `emAndamento`.

### 8. Ver um erro de regra de negócio

```sh
curl -si -u "$AUTH" -X POST $API/lotes/$LOTE_ID/pesagens -H 'Content-Type: application/json' \
  -d '{"data":"'$(date +%F)'","pesoMedioG":270}'
```

```http
HTTP/1.1 422
Content-Type: application/problem+json

{"detail":"O lote está finalizado e não aceita novas pesagens","status":422,"title":"Regra de negócio violada"}
```

## Endpoints

Todos exigem autenticação e respondem 401 sem ela.

| Método e caminho | O que faz | Respostas |
|---|---|---|
| `POST /empresas` | Cadastra uma empresa | 201, 400, 422 |
| `GET /empresas` | Lista as empresas | 200 |
| `POST /empresas/{empresaId}/standards/importacao` | Importa um CSV (`nome`, `arquivo` e `toleranciaPercentual` opcional) | 201 criado, 200 substituído, 400, 404, 413, 422 |
| `GET /standards` | Lista os standards com a empresa, por nome da empresa e do standard | 200 |
| `POST /lotes` | Cria um lote | 201, 400, 404 (standard), 422 |
| `GET /lotes?status=ATIVO\|FINALIZADO` | Lista os lotes (`status` opcional) | 200, 400 |
| `GET /lotes/{id}` | Consulta um lote | 200, 404 |
| `PUT /lotes/{id}` | Corrige o cadastro de um lote ativo (envie todos os campos) | 200, 400, 404, 422 |
| `POST /lotes/{id}/finalizacao` | Finaliza o lote (`dataFinalizacao` opcional) | 200, 400, 404, 422 |
| `GET /lotes/{id}/relatorio` | Relatório semanal | 200, 404 |
| `POST /lotes/{loteId}/pesagens` | Lança uma pesagem | 201, 400, 404, 422 |
| `GET /lotes/{loteId}/pesagens` | Lista as pesagens | 200, 404 |
| `DELETE /lotes/{loteId}/pesagens/{pesagemId}` | Exclui uma pesagem | 204, 404, 422 |
| `POST /lotes/{loteId}/mortalidades` | Lança mortalidade | 201, 400, 404, 422 |
| `GET /lotes/{loteId}/mortalidades` | Lista a mortalidade | 200, 404 |
| `DELETE /lotes/{loteId}/mortalidades/{mortalidadeId}` | Exclui um registro | 204, 404, 422 |

## Formato de erro

Os erros saem em `application/problem+json`, com `title`, `status` e `detail`.

| Status | Quando |
|---|---|
| 400 | Requisição inválida: JSON malformado, parâmetro com tipo errado, arquivo ausente |
| 401 | Sem credencial ou com credencial errada (com `WWW-Authenticate: Basic`) |
| 403 | Escrita disparada por outro site no navegador |
| 404 | Recurso não encontrado |
| 413 | Arquivo acima do limite (1 MB por arquivo, 2 MB por requisição) |
| 422 | Regra de negócio violada, inclusive campo obrigatório ausente e CSV inválido |
| 500 | Erro inesperado, sem expor detalhes internos |

## Regras principais

- A semana 1 começa no dia do alojamento, e cada semana tem 7 dias.
- O peso da semana é a média das pesagens, ponderada pela amostra (sem amostra, peso 1).
- A faixa vem do manual; sem ela, usa o peso esperado ± a tolerância do standard. Os limites contam como "dentro".
- Lote finalizado não aceita lançar nem excluir pesagem e mortalidade. Lotes nunca são apagados.
- O relatório é calculado a cada consulta, então reimportar um standard atualiza todos os lotes.

Detalhes em [docs/design-modelo-crescimento.md](docs/design-modelo-crescimento.md): o cálculo está na seção 6 e as decisões a confirmar com o cliente, na seção 9. A ordem das entregas está em [docs/roadmap.md](docs/roadmap.md).

## Fluxo de trabalho

Uma mudança pequena por branch e uma branch por PR. A `main` é protegida e só recebe PR com o CI verde.
