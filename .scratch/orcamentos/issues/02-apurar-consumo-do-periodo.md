# 02 - Apurar consumo do periodo

**What to build:** preencher o consumo do Periodo de referencia (`realizado`, `planejado`, `consumido`, `disponivel` e `excedido`) a partir das despesas das Categorias selecionadas e de suas descendentes, incluindo ocorrencias recorrentes e Parcelas virtuais. Ver a secao "Consumo" de `.scratch/orcamentos/spec.md`.

**Blocked by:** 01

**Status:** resolved

- [x] Somente despesas entram; receitas e Transferencias sao ignoradas.
- [x] Categorias selecionadas sao expandidas para todas as descendentes, e uma Categoria selecionada junto com sua descendente nao conta em dobro.
- [x] Despesas `EFETIVADA` compoem `realizado`; despesas `PLANEJADA` persistidas e ocorrencias virtuais compoem `planejado`.
- [x] Ocorrencias virtuais sao resolvidas pelas mesmas regras de `ResolverOcorrenciasRecorrentes` usadas por `ConsultarTransacoes`, sem duplicar a logica: respeitam Supressoes e excecoes, e uma ocorrencia materializada nao conta em dobro com sua versao virtual.
- [x] `disponivel` pode ser negativo, e `excedido` e verdadeiro somente quando `consumido > valorLimite`.
- [x] A apuracao recebe um intervalo de varios periodos e le as Transacoes uma unica vez. A listagem de varios Orcamentos nao faz uma consulta por periodo.
- [x] Testes HTTP cobrem cada regra acima, incluindo despesas fora do periodo, subcategorias, recorrencia mensal, Parcelamento e ocorrencia suprimida.
- [x] `.\mvnw.cmd verify -B` e aprovado.
