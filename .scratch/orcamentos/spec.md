# Orcamentos

Status: ready-for-agent

## Problem Statement

O Usuario registra receitas e despesas, mas nao tem como definir quanto pretende gastar com um objetivo (por exemplo, "Jantares fora") nem acompanhar, durante o periodo, quanto desse valor ja foi consumido. Sem isso, ele so percebe que gastou demais depois de olhar a linha do tempo inteira e somar manualmente as Transacoes das Categorias envolvidas.

Tambem nao existe forma de comparar o desempenho de um objetivo ao longo do tempo, como saber se o limite mensal de jantares foi respeitado nos ultimos seis meses.

## Solution

Introduzir o Orcamento: um limite de gasto em `BRL`, associado a uma ou mais Categorias, que se repete em Periodos do orcamento de N meses consecutivos a partir de um mes inicial.

O Orcamento armazena somente sua definicao. Periodos e consumo sao derivados sob demanda das Transacoes, da mesma forma que o saldo de uma Conta financeira (ver ADR 0016). Nao existe rotina de fechamento ou "reset": quando um periodo termina, o seguinte comeca naturalmente sem consumo, e os periodos anteriores podem ser recalculados a qualquer momento para formar o historico.

O consumo de um periodo soma as despesas das Categorias selecionadas e de todas as suas descendentes, separando o realizado (Transacoes efetivadas) do planejado (Transacoes planejadas e ocorrencias recorrentes virtuais).

## User Stories

1. As a Usuario autenticado, I want to cadastrar um Orcamento com nome, limite, quantidade de meses por periodo, mes inicial e Categorias, so that eu possa controlar quanto gasto com um objetivo.
2. As a Usuario autenticado, I want to escolher periodos de 1, 2, 3, 6 ou 12 meses, so that eu tenha orcamentos mensais, bimestrais, trimestrais, semestrais ou anuais.
3. As a Usuario autenticado, I want to escolher qualquer quantidade de meses entre 1 e 12, so that eu possa definir um periodo personalizado, como quadrimestral.
4. As a Usuario autenticado, I want to que os periodos comecem no mes inicial que escolhi, so that um orcamento trimestral possa seguir tanto o calendario quanto o meu proprio ciclo.
5. As a Usuario autenticado, I want to selecionar uma Categoria pai e ter suas subcategorias incluidas automaticamente, so that eu nao precise listar cada subcategoria.
6. As a Usuario autenticado, I want to listar meus Orcamentos com o consumo do periodo atual, so that eu veja rapidamente quanto ainda posso gastar em cada objetivo.
7. As a Usuario autenticado, I want to ver separadamente o realizado e o planejado do periodo, so that eu saiba o que ja gastei e o que ainda esta previsto.
8. As a Usuario autenticado, I want to ver o valor disponivel, inclusive negativo, so that eu saiba quanto falta ou quanto ultrapassei o limite.
9. As a Usuario autenticado, I want to saber se um periodo foi excedido, so that eu identifique objetivos estourados sem fazer contas.
10. As a Usuario autenticado, I want to que ocorrencias de recorrencias e parcelas ainda nao efetivadas entrem como planejado, so that compromissos futuros ja reduzam meu disponivel.
11. As a Usuario autenticado, I want to consultar os periodos anteriores de um Orcamento, so that eu acompanhe meu desempenho ao longo do tempo.
12. As a Usuario autenticado, I want to escolher ate qual mes e quantos periodos ver no historico, so that eu possa analisar janelas diferentes.
13. As a Usuario autenticado, I want to consultar um Orcamento que comeca no futuro, so that eu possa planejar um objetivo antes de ele comecar.
14. As a Usuario autenticado, I want to editar todos os dados de um Orcamento, so that eu possa ajustar limite, periodicidade e Categorias.
15. As a Usuario autenticado, I want to excluir um Orcamento, so that objetivos abandonados nao poluam minha lista.
16. As a Usuario autenticado, I want to que excluir um Orcamento nao altere nenhuma Transacao, so that meus registros financeiros fiquem intactos.
17. As a Usuario autenticado, I want to receber erros de validacao claros para nome, limite, periodicidade, mes inicial e Categorias, so that eu possa corrigir o cadastro.
18. As a Usuario autenticado, I want to impedir dois Orcamentos com o mesmo nome, so that eu consiga distingui-los.
19. As a Usuario autenticado, I want to acessar somente meus Orcamentos e usar somente minhas Categorias, so that meus dados fiquem isolados.
20. As a cliente da API, I want to ter contratos tipados e documentados no OpenAPI, so that o frontend integre sem depender de entidades.
21. As a pessoa mantenedora, I want to que o calculo de consumo reaproveite as regras de projecao de recorrencias existentes, so that Orcamentos e a consulta de Transacoes nunca divirjam.
22. As a pessoa mantenedora, I want to validar o comportamento pela API com PostgreSQL real, so that o fluxo seja testado como sera usado.

## Implementation Decisions

### Modulo e casos de uso

- Novo modulo de dominio `orcamento`, seguindo a ADR 0001 e o fluxo `Resource -> mapper MapStruct -> caso de uso -> repository Panache`.
- Casos de uso: `CadastrarOrcamento`, `EditarOrcamento`, `ExcluirOrcamento`, `ListarOrcamentos` e `ConsultarPeriodosOrcamento`.
- Toda busca e alteracao restringe pelo Usuario autenticado. Orcamento inexistente e Orcamento alheio sao indistinguiveis (`404`). Categoria inexistente, alheia ou duplicada segue o tratamento ja usado nos filtros de Transacoes.

### Definicao do Orcamento

- `nome`: obrigatorio, ate 120 caracteres, sem espacos externos, unico por Usuario sem diferenciar caixa.
- `valorLimite`: obrigatorio, positivo, mesma validacao monetaria de Transacoes, em `BRL`. Nao existe campo de moeda nesta entrega, porque o MVP so aceita `BRL`.
- `mesesPorPeriodo`: inteiro de 1 a 12. Mensal, bimestral, trimestral, semestral e anual sao apenas 1, 2, 3, 6 e 12; outros valores sao periodos personalizados. Nao existe enum de frequencia.
- `mesInicial`: mes no formato `yyyy-MM`, que pode estar no passado ou no futuro.
- `categoriaIds`: lista nao vazia de Categorias do Usuario. Uma nova associacao exige Categoria ativa; uma associacao existente pode ser mantida apos a inativacao, como ja acontece em Transacoes.
- Selecionar uma Categoria e uma de suas descendentes e permitido e nao conta em dobro.
- A edicao substitui a representacao completa. Concorrencia segue o mesmo padrao das Contas financeiras (`VER_REGISTRO` via `EntidadeBase`).
- A exclusao e definitiva e remove apenas o Orcamento e suas associacoes com Categorias.

### Periodos

- O periodo `k` (com `k >= 0`) cobre do mes `mesInicial + k * mesesPorPeriodo` ate o mes `mesInicial + (k + 1) * mesesPorPeriodo - 1`, com os dois extremos inclusivos e todos os dias de cada mes.
- Nao existe periodo antes de `mesInicial`.
- O Periodo de referencia e o que contem a data atual no fuso do Usuario, ou o mes informado em `mes` na listagem. Se o Orcamento ainda nao comecou, o Periodo de referencia e o primeiro periodo.
- O calculo de periodos e logica de dominio pura e sem I/O, testavel isoladamente.

### Consumo

- Entram somente Transacoes do tipo despesa cuja Categoria seja uma das selecionadas ou descendente delas, com Data financeira dentro do periodo, em qualquer Conta financeira do Usuario.
- Receitas nao abatem o consumo nesta entrega, nem mesmo estornos na mesma Categoria. Transferencias nao possuem Categoria e ficam fora naturalmente.
- `realizado`: soma das despesas `EFETIVADA`.
- `planejado`: soma das despesas `PLANEJADA` persistidas e das ocorrencias recorrentes e Parcelas virtuais projetadas no periodo, respeitando Supressoes e excecoes. As ocorrencias virtuais devem ser resolvidas pelas mesmas regras de `ResolverOcorrenciasRecorrentes` usadas por `ConsultarTransacoes`, sem duplicar a logica de projecao.
- `consumido = realizado + planejado`; `disponivel = valorLimite - consumido`, que pode ser negativo; `excedido = consumido > valorLimite`.
- A hierarquia de Categorias usada e a atual no momento da consulta. Como o numero de Categorias por Usuario e pequeno, carregar as Categorias do Usuario e expandir as descendentes em memoria e aceitavel.
- Consumo, periodos e historico usam sempre a definicao atual do Orcamento. Editar limite, periodicidade, mes inicial ou Categorias recalcula retroativamente todo o historico (ADR 0016).
- Para listar varios Orcamentos e para o historico, o consumo deve ser apurado em uma unica leitura do intervalo total, nao com uma consulta por periodo.

### Persistencia

- Migration incremental `V12`, sem alterar a `V1`.
- `TB009_ORCAMENTO`: identificador UUID, Usuario, `STR_NOME`, `DEC_VALOR_LIMITE NUMERIC(19,4)`, `INT_MESES_PERIODO`, `DAT_MES_INICIAL` e colunas de `EntidadeBase`. Constraints: limite positivo, meses entre 1 e 12, mes inicial no primeiro dia do mes, nome nao vazio, unicidade de `(ID_USUARIO, LOWER(STR_NOME))`, e unicidade de `(ID_REGISTRO, ID_USUARIO)` para FK composta.
- `TB010_ORCAMENTO_CATEGORIA`: Orcamento, Categoria e Usuario, com PK `(Orcamento, Categoria)`. A FK composta para o Orcamento usa `ON DELETE CASCADE`, e a FK composta para a Categoria usa `ON DELETE RESTRICT`. Isso garante no banco que o Orcamento e a Categoria pertencem ao mesmo Usuario.
- A entidade JPA guarda o mes inicial como `LocalDate` no primeiro dia do mes; o contrato HTTP usa `YearMonth`.

### Contrato HTTP

- `POST /api/orcamentos` -> `201` com o Orcamento e o consumo do Periodo de referencia.
- `GET /api/orcamentos?mes=yyyy-MM` -> lista ordenada por nome, cada item com o consumo do Periodo de referencia do mes informado. `mes` e opcional, segue o formato e a validacao de `ate` (`400` quando invalido) e usa por padrao o mes atual no fuso do Usuario.
- `GET /api/orcamentos/{orcamentoId}` -> Orcamento com o consumo do Periodo de referencia.
- `PUT /api/orcamentos/{orcamentoId}` -> representacao completa; retorna o Orcamento atualizado.
- `DELETE /api/orcamentos/{orcamentoId}` -> `204`.
- `GET /api/orcamentos/{orcamentoId}/periodos?ate=yyyy-MM&quantidade=N` -> o periodo que contem `ate` e os `N - 1` anteriores, em ordem cronologica e sem periodos anteriores ao mes inicial. `ate` usa por padrao o mes atual no fuso do Usuario; `quantidade` usa 6 por padrao e aceita de 1 a 12. Um `ate` anterior ao mes inicial retorna lista vazia.
- Resposta do Orcamento: `id`, `nome`, `valorLimite`, `mesesPorPeriodo`, `mesInicial`, `categorias` (`id`, `nome`, `ativo`) e `periodoReferencia`.
- Resposta de periodo: `mesInicial`, `mesFinal`, `valorLimite`, `realizado`, `planejado`, `consumido`, `disponivel` e `excedido`.
- Erros seguem a RFC 9457 (ADR 0007), as respostas sao tipadas e o contrato OpenAPI fica nas interfaces de resources (ADRs 0012 e 0013). Logs HTTP nao registram valores financeiros (ADR 0008).

### Documentacao

- O `CONTEXT.md` recebe os termos Orcamento, Periodo do orcamento, Periodo de referencia e Consumo do orcamento, alem das intencoes dos casos de uso.
- A ADR 0016 registra que o Orcamento e derivado, sem fechamento de periodos.
- Ao concluir, o `docs/modelo-financeiro.md` recebe as novas tabelas e uma secao de Orcamentos, o `README.md` passa a citar a funcionalidade e o roadmap marca o que foi entregue.

## Testing Decisions

- O seam principal sao testes HTTP com `@QuarkusTest`, REST Assured e PostgreSQL real, verificando comportamento observavel.
- O calculo de periodos tem testes de unidade puros: periodo mensal, bimestral, trimestral, semestral, anual e personalizado; virada de ano; data antes do mes inicial; data exatamente no primeiro e no ultimo mes de um periodo.
- Cadastro: dados validos; normalizacao do nome; nome duplicado sem diferenciar caixa; limite zero ou negativo; `mesesPorPeriodo` 0 e 13; lista de Categorias vazia; Categoria alheia; Categoria inativa em nova associacao.
- Consumo: despesas efetivadas entram no realizado; despesas planejadas entram no planejado; receitas e Transferencias sao ignoradas; despesas de subcategorias entram; uma Categoria e sua descendente selecionadas juntas nao contam em dobro; despesas fora do periodo sao ignoradas; ocorrencias recorrentes virtuais e Parcelas entram no planejado; ocorrencias suprimidas nao entram; uma ocorrencia efetivada nao conta em dobro com sua versao virtual; disponivel negativo e `excedido` quando o limite e ultrapassado.
- Periodo de referencia: Orcamento iniciado no passado usa o periodo atual; Orcamento futuro usa o primeiro periodo; a data atual e calculada no fuso do Usuario.
- Listagem com `mes`: o periodo do mes informado, passado ou futuro, com consumo apenas desse periodo; mes anterior ao inicio do Orcamento usa o primeiro periodo; formato invalido retorna `400`; orcamentos alheios nao aparecem.
- Historico: quantidade padrao, `ate` explicito, corte no mes inicial, `ate` anterior ao inicio e limites de `quantidade`.
- Edicao: substitui todos os campos; mudar Categorias ou periodicidade recalcula o historico; manter uma Categoria ja associada e depois inativada e permitido.
- Exclusao: retorna `204`, o Orcamento deixa de existir e as Transacoes permanecem intactas.
- Isolamento: Orcamentos alheios retornam `404` em consulta, edicao, exclusao e historico; requisicao sem autenticacao retorna `401`.
- Migration: teste em schema proprio, migrando ate a `V11`, preparando dados existentes e aplicando a `V12`; verifica as constraints de limite, de meses, do primeiro dia do mes e de Usuario coerente entre Orcamento e Categoria.

## Out of Scope

- Receitas e estornos abatendo o consumo. E uma duvida em aberto do produto; a regra pode mudar sem alterar o schema.
- Moedas diferentes de `BRL`.
- Periodos em dias, intervalos avulsos de datas e periodos maiores que 12 meses.
- Historico com o limite ou as Categorias que valiam em cada periodo (versionamento da definicao).
- Sobra transferida para o periodo seguinte (rollover).
- Alertas e notificacoes de consumo.
- Filtrar o Orcamento por Conta financeira.
- Arquivar ou inativar um Orcamento sem exclui-lo.

## Further Notes

- O roadmap ja preve Orcamentos como primeira capacidade depois do MVP. Esta especificacao adota a semantica "realizado e planejado" do roadmap. Alertas ficam para depois.
- Se receitas passarem a abater o consumo, a mudanca fica concentrada na apuracao do consumo e nos testes correspondentes.
