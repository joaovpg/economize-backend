# 04 - Consultar periodos anteriores

**What to build:** expor o historico de desempenho de um Orcamento com `GET /api/orcamentos/{orcamentoId}/periodos?ate=yyyy-MM&quantidade=N`, calculado sempre com a definicao atual (ADR 0016), e atualizar a documentacao de dominio para o estado entregue. Ver `.scratch/orcamentos/spec.md`.

**Blocked by:** 02

**Status:** ready-for-agent

- [ ] `ConsultarPeriodosOrcamento` retorna o periodo que contem `ate` e os `N - 1` anteriores, em ordem cronologica e sem periodos anteriores ao mes inicial.
- [ ] `ate` usa por padrao o mes atual no fuso do Usuario; `quantidade` usa 6 por padrao, aceita de 1 a 12, e valores fora disso retornam `400`.
- [ ] Um `ate` anterior ao mes inicial retorna lista vazia.
- [ ] Cada periodo traz `mesInicial`, `mesFinal`, `valorLimite`, `realizado`, `planejado`, `consumido`, `disponivel` e `excedido`, apurados em uma unica leitura do intervalo.
- [ ] Editar Categorias ou periodicidade recalcula o historico retroativamente, e um teste demonstra isso.
- [ ] Orcamento alheio ou inexistente retorna `404`.
- [ ] `docs/modelo-financeiro.md` recebe as novas tabelas e uma secao de Orcamentos, `README.md` cita a funcionalidade e `docs/roadmap.md` marca o que foi entregue.
- [ ] `.\mvnw.cmd verify -B` e aprovado.
