# ADR 0016: Orcamento derivado, sem fechamento de periodos

## Status

Aceita.

## Contexto

Um Orcamento define um limite de gasto em `BRL` para um conjunto de Categorias, repetido em periodos de 1 a 12 meses a partir de um mes inicial. Na visao do Usuario, o Orcamento "reseta" quando um periodo termina. Ele tambem quer comparar o desempenho entre periodos anteriores.

Implementar o reset como estado persistido exigiria uma rotina agendada para fechar periodos, reprocessamento sempre que uma Transacao retroativa fosse criada, editada ou excluida, e cuidado com fusos horarios e com Usuarios inativos. O Economize ja evita esse tipo de estado: o saldo de uma Conta financeira nao e armazenado, e sim derivado das Transacoes (ver ADR 0004).

## Decisao

O Orcamento persiste somente sua definicao: nome, limite, meses por periodo, mes inicial e Categorias.

- Periodos sao calculados a partir do mes inicial e da quantidade de meses por periodo. Nao ha registro de periodo nem rotina de fechamento.
- O consumo de qualquer periodo, atual ou anterior, e apurado sob demanda a partir das despesas das Categorias selecionadas e de suas descendentes, incluindo ocorrencias recorrentes virtuais.
- O historico usa sempre a definicao atual. Editar limite, periodicidade, mes inicial ou Categorias recalcula retroativamente todos os periodos.

## Alternativas consideradas

- **Fechamento agendado com consumo persistido por periodo:** rejeitada porque cria estado derivado que fica desatualizado a cada Transacao retroativa e depende de infraestrutura de agendamento.
- **Versionar a definicao do Orcamento:** rejeitada nesta entrega porque o ganho (historico com o limite vigente em cada periodo) nao justifica o custo de modelagem e de consulta. Pode ser adicionada depois, sem migrar consumo, ja que o consumo nunca e armazenado.

## Consequencias

- O "reset" e implicito: o periodo seguinte comeca sem consumo, e nao existe tarefa a executar na virada.
- O consumo sempre reflete o estado atual das Transacoes, inclusive correcoes retroativas.
- O historico pode mudar quando o Usuario edita o Orcamento. Esse comportamento e intencional e precisa ficar claro na interface.
- Consultar varios Orcamentos ou varios periodos exige apurar o consumo de forma agregada, em uma unica leitura do intervalo, para evitar uma consulta por periodo.
- Recursos futuros que dependam de periodos encerrados imutaveis, como rollover ou alertas historicos, precisarao revisitar esta decisao.
