# 02 - Apurar consumo do periodo

**What to build:** preencher o consumo do Periodo de referencia (`realizado`, `planejado`, `consumido`, `disponivel` e `excedido`) a partir das despesas das Categorias selecionadas e de suas descendentes, incluindo ocorrencias recorrentes e Parcelas virtuais. Ver a secao "Consumo" de `.scratch/orcamentos/spec.md`.

**Blocked by:** 01

**Status:** ready-for-agent

- [ ] Somente despesas entram; receitas e Transferencias sao ignoradas.
- [ ] Categorias selecionadas sao expandidas para todas as descendentes, e uma Categoria selecionada junto com sua descendente nao conta em dobro.
- [ ] Despesas `EFETIVADA` compoem `realizado`; despesas `PLANEJADA` persistidas e ocorrencias virtuais compoem `planejado`.
- [ ] Ocorrencias virtuais sao resolvidas pelas mesmas regras de `ResolverOcorrenciasRecorrentes` usadas por `ConsultarTransacoes`, sem duplicar a logica: respeitam Supressoes e excecoes, e uma ocorrencia materializada nao conta em dobro com sua versao virtual.
- [ ] `disponivel` pode ser negativo, e `excedido` e verdadeiro somente quando `consumido > valorLimite`.
- [ ] A apuracao recebe um intervalo de varios periodos e le as Transacoes uma unica vez. A listagem de varios Orcamentos nao faz uma consulta por periodo.
- [ ] Testes HTTP cobrem cada regra acima, incluindo despesas fora do periodo, subcategorias, recorrencia mensal, Parcelamento e ocorrencia suprimida.
- [ ] `.\mvnw.cmd verify -B` e aprovado.
