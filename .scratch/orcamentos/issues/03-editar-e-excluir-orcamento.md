# 03 - Editar e excluir Orcamento

**What to build:** permitir que o Usuario substitua todos os dados de um Orcamento e o exclua definitivamente, sem efeito sobre as Transacoes. Ver `.scratch/orcamentos/spec.md`.

**Blocked by:** 01

**Status:** resolved

- [x] `PUT /api/orcamentos/{orcamentoId}` (`EditarOrcamento`) substitui nome, limite, meses por periodo, mes inicial e Categorias com as mesmas validacoes do cadastro.
- [x] Uma nova associacao exige Categoria ativa; manter uma Categoria ja associada e depois inativada e permitido.
- [x] A concorrencia segue o padrao das Contas financeiras.
- [x] `DELETE /api/orcamentos/{orcamentoId}` (`ExcluirOrcamento`) retorna `204`, remove as associacoes com Categorias e preserva todas as Transacoes.
- [x] Orcamento alheio ou inexistente retorna `404` na edicao e na exclusao.
- [x] Testes HTTP cobrem edicao valida, validacoes, Categoria inativa mantida e recusada, exclusao e isolamento.
- [x] `.\mvnw.cmd verify -B` e aprovado.
