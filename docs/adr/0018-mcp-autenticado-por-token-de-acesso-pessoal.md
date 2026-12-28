# ADR 0018: MCP autenticado por Token de acesso pessoal

## Status

Aceita. Complementa a ADR 0011.

## Contexto

O Usuario quer que um agente de IA consulte seus dados financeiros para analisar gastos, sem exportar e enviar relatorios. O Model Context Protocol (MCP) e o contrato que esses agentes usam. A autenticacao do MCP viaja no header `Authorization`, que a ADR 0011 proibe em toda a API, e a sessao por cookie dura poucos minutos e pertence ao navegador.

A especificacao do MCP recomenda OAuth 2.1, que exige um servidor de autorizacao proprio ou contratado.

## Decisao

- O MCP e um adapter de entrada da mesma aplicacao, em `/mcp`, fora de `/api`. Cada modulo de dominio expoe suas ferramentas em um pacote `mcp`, que chama os mesmos casos de uso do adapter HTTP.
- `/mcp` aceita somente Token de acesso pessoal, em `Authorization: Bearer`. O cookie e o JWT de sessao nao valem em `/mcp`, e o token nao vale em `/api`. Assim, um token nao consegue criar outros tokens.
- O token e aleatorio (256 bits), com prefixo `economize_pat_`, exibido uma unica vez. O banco guarda apenas o SHA-256: um segredo com essa entropia nao precisa de hash lento.
- Cada requisicao verifica no banco a expiracao, a revogacao e se o Usuario esta ativo, de modo que a revogacao vale imediatamente.
- A expiracao e obrigatoria, de 1 a 365 dias. Criar um token exige a senha, para que uma sessao sequestrada nao vire um acesso duradouro.
- O unico escopo e `financas:leitura`. O MCP nao cria, altera nem exclui dados.
- Calculos de saldo e totais acontecem no servidor. A ADR 0004 os deixa para o frontend, mas um modelo de linguagem erra somas longas.

## Alternativas consideradas

- **OAuth 2.1 com servico externo ou Keycloak:** adiada pelo custo operacional e pela dependencia externa. Trocar a autenticacao depois nao altera as ferramentas.
- **JWT de longa duracao como token:** rejeitado porque revoga-lo exigiria consultar o banco de qualquer forma.
- **MCP em servico separado:** rejeitado por exigir outro deploy e duplicar o acesso aos dados.
- **Gerar ferramentas a partir do OpenAPI:** rejeitado porque os endpoints atendem telas e produziriam muitas ferramentas inadequadas para perguntas.

## Consequencias

- Clientes que so aceitam OAuth, como o ChatGPT segundo a documentacao de dezembro de 2026, nao conseguem se conectar.
- Os dados consultados sao enviados ao provedor do agente escolhido pelo Usuario.
- Descricoes de Transacoes sao texto livre e podem conter instrucoes maliciosas. Ferramentas somente leitura impedem que elas alterem dados; `observacoes` nao e exposto.
- O limite de uso fica em memoria e pressupoe uma unica instancia da aplicacao.
