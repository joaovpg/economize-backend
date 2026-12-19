# 01 - Cadastrar e consultar Orcamento

**What to build:** permitir que o Usuario cadastre um Orcamento com nome, limite, meses por periodo, mes inicial e Categorias, e consulte ou liste seus Orcamentos com o Periodo de referencia calculado. Esta fatia entrega a migration, o modulo `orcamento` e o calculo de periodos. O consumo ainda volta zerado e e implementado na issue 02. Ver `.scratch/orcamentos/spec.md`.

**Blocked by:** None - can start immediately.

**Status:** ready-for-agent

- [ ] A migration incremental `V12` cria `TB009_ORCAMENTO` e `TB010_ORCAMENTO_CATEGORIA` com as constraints da spec (limite positivo, meses de 1 a 12, primeiro dia do mes, nome nao vazio, nome unico sem diferenciar caixa e FKs compostas com o Usuario), sem alterar a `V1`.
- [ ] O modulo `orcamento` segue a ADR 0001 e o fluxo Resource -> mapper -> caso de uso -> repository, com `CadastrarOrcamento` e `ListarOrcamentos`.
- [ ] `POST /api/orcamentos` valida nome, `valorLimite`, `mesesPorPeriodo`, `mesInicial` (`yyyy-MM`) e `categoriaIds` nao vazio; exige Categorias ativas do proprio Usuario e retorna `201`.
- [ ] `GET /api/orcamentos` e `GET /api/orcamentos/{orcamentoId}` retornam os Orcamentos do Usuario com `categorias` e `periodoReferencia`; Orcamento alheio ou inexistente retorna `404`.
- [ ] O calculo de periodos e uma logica de dominio pura, com testes de unidade cobrindo todas as periodicidades, virada de ano, inicio futuro e as bordas de cada periodo.
- [ ] O Periodo de referencia usa a data atual no fuso do Usuario, ou o primeiro periodo quando o Orcamento ainda nao comecou.
- [ ] Os contratos sao tipados, documentados no OpenAPI pelas interfaces de resources e devolvem erros RFC 9457.
- [ ] Testes HTTP cobrem cadastro valido, validacoes, nome duplicado, Categoria alheia ou inativa, isolamento entre Usuarios e `401`.
- [ ] Um teste de migration PostgreSQL real aplica a `V12` sobre um schema na `V11` com dados e verifica as constraints.
- [ ] `.\mvnw.cmd verify -B` e aprovado.
