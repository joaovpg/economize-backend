# 02 - Expor ferramentas MCP somente leitura

**What to build:** as sete ferramentas, os casos de uso `ConsultarSaldos` e `ResumirTransacoes` e o interceptor transversal. Ver `.scratch/mcp-token-acesso/spec.md`, seção "Ferramentas MCP".

**Blocked by:** 01 - Gerir Token de acesso pessoal e autenticar `/mcp`.

**Status:** resolved

- [x] As sete ferramentas aparecem em `tools/list` com descrições, parâmetros opcionais corretos e anotações de somente leitura.
- [x] Cada ferramenta tem teste de sucesso com `McpAssured` e de isolamento entre Usuários.
- [x] O saldo de uma data coincide com o Saldo de abertura do mês seguinte quando a data é o último dia do mês, inclusive com Transferências e ocorrências virtuais; os testes atuais de Transações continuam passando.
- [x] O resumo é testado com realizado, planejado, virtual, sem Categoria, subcategoria, vários meses e Transferências ignoradas.
- [x] O extrato é testado na virada de página, além da última página e sem expor `observacoes`.
- [x] Parâmetros inválidos, recurso alheio, limite de uso e erro inesperado devolvem erro de ferramenta sem vazar detalhes internos.
- [x] Um teste garante que os logs não contêm argumentos nem o segredo.
