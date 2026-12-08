# GranjaApi — Design do MVP de controle de crescimento

Status: aprovado (2026-12-03). Mudanças de regra devem atualizar este arquivo na mesma PR.

## 1. Intenção e porquê
Um cliente avicultor (poedeiras) controla hoje o crescimento dos lotes em planilha e quer algo mais prático de visualizar e acessar. O sistema deve responder, a cada semana e para cada lote: **o peso está de acordo com o manual da raça?** O financeiro (entradas e saídas) vem depois do MVP.

## 2. Metas, não-metas, anti-metas
**Metas**
- Cadastrar os standards (manuais) das 8 raças, importando por CSV.
- Registrar pesagens e mortalidade de lotes novos (pintainhas), vários lotes de raças diferentes ao mesmo tempo.
- Relatório semanal por lote com peso real × esperado, status (abaixo / dentro / acima) e gráfico.
- Lotes finalizados ficam guardados, nunca são apagados. Registros podem ser corrigidos: o lote ativo é editado; pesagem e mortalidade são excluídas e lançadas de novo.
- Guardar no standard, quando o manual trouxer, o consumo de ração e a energia esperados por semana (colunas opcionais, vazias quando ausentes).

**Não-metas (MVP)**
- Financeiro, produção de ovos.
- Lançar o consumo real de ração e compará-lo com o manual (fase 2, depende do cliente).
- Alerta de troca de tipo de ração por peso (fase 2).
- Modelar a Tabela 6 do manual (níveis de nutrientes por tipo de dieta), que não é semanal.
- Importar histórico da planilha.
- Multiusuário, multi-granja, outras espécies além de poedeiras.

**Anti-metas** (falha mesmo que "funcione")
- Ter de alterar tabelas quando o cliente responder sobre frequência de pesagem, amostra ou galpões.
- Relatório que fique incoerente depois de editar uma pesagem ou reimportar um standard.

## 3. Restrições
Java 21, Spring Boot, Postgres (Docker), Flyway, MapStruct, Testcontainers, CI no GitHub Actions. Acesso só de admin, uma granja. As migrations são criadas em partes pequenas (ver `roadmap.md`).

## 4. Abordagens consideradas (pesagem)
- **A. Uma linha por lote por semana.** Simples, espelha a planilha. Quebra se houver mais de uma pesagem por semana ou pesagem por amostra.
- **B. Tabela de pesagens + resumo semanal calculado.** Um pouco mais de trabalho, aguenta qualquer frequência e amostra sem mudar o esquema. **Escolhida.**
- **C. Peso ave a ave.** Permite uniformidade, mas muito mais digitação e nenhum sinal de que o cliente precisa. Descartada para o MVP.

## 5. Modelo de dados
*("Minha escolha" = decisão de projeto a revisar com o cliente.)*

| Tabela | Campos principais |
|---|---|
| `tb_empresa` | fornecedora, dona do standard |
| `tb_standard` | empresa_id, nome da raça/linhagem, `tolerancia_percentual` (nullable; só usado se o manual não trouxer faixa) |
| `tb_metrica` | standard_id, `semana`, `peso_esperado_g`, `peso_min_g` e `peso_max_g` (nullable), `energia_kj_ave_dia`, `consumo_g_ave_dia`, `consumo_acumulado_g` (todas nullable) |
| `tb_lote` | standard_id, código, `data_alojamento`, `quantidade_inicial`, status ATIVO/FINALIZADO, `data_finalizacao`, `galpao` e `origem` (nullable) |
| `tb_pesagem` | lote_id, `data`, `peso_medio_g`, `tamanho_amostra` (nullable), observação |
| `tb_mortalidade` | lote_id, `data`, `quantidade`, `motivo` (nullable) |

O código do lote é único no sistema, sem diferenciar maiúsculas de minúsculas nem espaços nas pontas, e não pode ser vazio. `data_finalizacao` existe se, e somente se, o status é `FINALIZADO`.

O nome do standard é único por empresa, sem diferenciar maiúsculas de minúsculas nem espaços nas pontas, e não pode ser vazio. A tolerância fica entre 0 e 100.

- Não existe tabela de "desempenho do lote": o resumo semanal é **calculado** (ver 6). *Minha escolha:* os registros são editáveis e o standard pode ser reimportado, então guardar o resultado geraria dados desatualizados.
- Não há tabela de usuários: o único admin vem das variáveis `ADMIN_USUARIO` e `ADMIN_SENHA`.
- O nome da empresa é único, sem diferenciar maiúsculas de minúsculas nem espaços nas pontas, e não pode ser vazio.
- `galpao` e `origem` são colunas opcionais no lote (itens em aberto; sem custo se ficarem vazias).
- Guardar energia e consumo vazios no standard evita refatorar quando o consumo real entrar.

## 6. Regras de cálculo (CalculoLote)
- **Semana do lote** = (idade em dias desde `data_alojamento` ÷ 7, arredondado para baixo) + 1. O manual Lohmann Brown-Lite começa na semana 1.
- **Peso real da semana:** média das pesagens da semana, ponderada pelo `tamanho_amostra` (se vazio, peso 1). *Minha escolha.*
- **Faixa:** se a métrica tem `peso_min_g`/`peso_max_g`, usa-os (é o caso do Lohmann Brown-Lite); senão usa `peso_esperado_g ± tolerancia_percentual`. *Minha escolha:* outros manuais podem trazer só o alvo. A tolerância é configurável por standard, com padrão provisório de ±5% a confirmar com o cliente.
- **Status:** abaixo / dentro / acima da faixa (limites inclusivos: peso igual ao mínimo ou ao máximo é "dentro"), com diferença em gramas e em %.
- **Aves vivas** = quantidade inicial − mortalidade acumulada; também mostra mortalidade acumulada em %.
- **Semana sem pesagem:** aparece no relatório como "sem pesagem", sem status.
- **Relatório** vai da semana 1 até a semana de referência (hoje, para lote ativo; `data_finalizacao`, para finalizado), limitada à última semana do standard.

## 7. Importação de standard (CSV)
Colunas: `semana`, `peso_esperado_g`, `peso_min_g` (opcional), `peso_max_g` (opcional), `energia_kj_ave_dia` (opcional), `consumo_g_ave_dia` (opcional), `consumo_acumulado_g` (opcional). Valida duplicidade e semanas faltando; substitui as métricas do standard de forma atômica. Como o relatório é calculado, a reimportação atualiza todos os lotes sem inconsistência. O arquivo aceita no máximo 200 semanas (o Lohmann Brown-Lite tem 95).

Deve aceitar CSV exportado do Excel brasileiro: BOM, separador `;`, vírgula decimal, linhas em branco no fim.

Arquivo de exemplo, conferido contra as Tabelas 5 e 16 do manual Lohmann Brown-Lite: `docs/exemplos/lohmann_brown_lite_standard.csv` (semanas 1–95; energia/consumo preenchidos só até a semana 19). Como a importação **substitui** as métricas, cada standard é importado com um único arquivo completo.

## 8. Relatório semanal (por lote)
Tabela: semana, peso real, esperado, diferença (g e %), status, aves vivas, mortalidade acumulada. Gráfico de linhas real × esperado (com faixa).

Endpoint: `GET /lotes/{id}/relatorio`. O cabeçalho traz `loteId`, `codigo`, `standardId`, `standardNome`, `status`, `dataAlojamento`, `dataFinalizacao`, `dataReferencia` (data até onde o relatório foi calculado) e `quantidadeInicial`, seguidos de `semanas`. Em cada semana, `emAndamento` marca a semana corrente de um lote ativo, cujo peso ainda é parcial.

## 9. Itens em aberto (dependem do cliente)
Frequência de pesagem; amostra ou lote inteiro; galpões; origem do lote; se o cliente quer lançar consumo real (fase 2); valor da tolerância para manuais sem faixa. Unidade: gramas (assumido). Os 8 manuais ainda precisam ser conferidos: o Lohmann Brown-Lite traz faixa e começa na semana 1, os outros podem diferir.

Um lote **ativo** pode ter o cadastro corrigido (código, standard, alojamento, quantidade, galpão e origem), desde que o alojamento não fique depois de um lançamento e a quantidade não fique abaixo da mortalidade acumulada nem da maior amostra. Lote finalizado não é alterado.

Decisões minhas a confirmar: lote finalizado bloqueia criar/editar/excluir pesagem e mortalidade; pesagem e mortalidade podem ser excluídas (correção de digitação), lote nunca; mortalidade acumulada não pode passar da quantidade inicial; pesagem e mortalidade só aceitam data entre o alojamento e hoje (ou a finalização); pesagem sem `tamanho_amostra` entra na média com peso 1, então quase não pesa quando misturada com pesagens de amostra grande; confirmar com o cliente se amostra deve ser obrigatória; a data de alojamento não pode ser futura; o código do lote não aceita quebra de linha nem tabulação; a finalização do lote não pode ter data posterior a hoje nem anterior ao alojamento, e é rejeitada se já houver pesagem ou mortalidade depois dessa data; pesagem não tem edição (exclui e lança de novo); o peso médio aceita no máximo 2 casas decimais; o tamanho da amostra não passa da quantidade inicial do lote; mortalidade não tem edição (exclui e lança de novo); a mortalidade acumulada é a soma de todos os registros do lote e pode chegar a zero aves vivas; o relatório de lote finalizado termina na semana da finalização; a semana em andamento aparece marcada porque o peso dela ainda é parcial.

## 10. Deixado ao implementador
Nomes de colunas/índices, escolha do componente de gráfico (Vaadin), paginação e ordenação das listas. O formato de erros da API escolhido é `ProblemDetail` (`application/problem+json`), com 422 para regra de negócio, 404 para recurso inexistente e 500 genérico para o resto.
