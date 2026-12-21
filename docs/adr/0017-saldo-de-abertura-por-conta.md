# ADR 0017: Saldo de abertura por Conta financeira

## Status

Aceita. Substitui parcialmente a ADR 0004.

## Contexto

A ADR 0004 define um unico Saldo de abertura consolidado, sujeito ao filtro de Categoria, e recusa saldos por Conta financeira. Com esse desenho, o frontend nao consegue filtrar a linha do tempo por conta sem nova consulta, e um filtro de Categoria altera a base do saldo de todas as contas ao mesmo tempo.

## Decisao

- A consulta de Transacoes devolve o Saldo de abertura de cada Conta financeira consultada, inclusive inativas e as que ainda nao possuem movimento. Uma Conta financeira cujo saldo inicial comeca depois do corte tem saldo de abertura zero. O consolidado em `saldoAbertura` e a soma desses saldos.
- `saldoAbertura` continua sendo enviado, marcado como obsoleto no contrato OpenAPI, sem data de remocao.
- Somente o filtro de Conta financeira altera o Saldo de abertura. Os filtros de Categoria, de receitas e despesas sem Categoria e de Transferencias afetam apenas os itens da linha do tempo.

## Alternativas consideradas

- **Substituir `saldoAbertura` de imediato:** rejeitada porque quebra o cliente atual, que ainda le o campo consolidado.
- **Manter o filtro de Categoria no Saldo de abertura:** rejeitada porque gera um valor que nao corresponde ao saldo de nenhuma conta nem ao saldo real do dia.

## Consequencias

- O valor de `saldoAbertura` muda para quem consulta com `categoriaId`, porque deixa de aplicar esse filtro a base.
- Com filtro de Categoria ou de Transferencias, o Saldo de abertura somado aos itens filtrados nao resulta no saldo real do dia. Para saldos diarios reais, o frontend deve consultar sem esses filtros e filtrar na tela.
- A remocao de `saldoAbertura` fica para outra entrega, depois que o cliente migrar para `saldosAberturaPorConta`.
