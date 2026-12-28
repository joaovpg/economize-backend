# 01 - Gerir Token de acesso pessoal e autenticar `/mcp`

**What to build:** criar, listar e revogar Tokens de acesso pessoal e proteger `/mcp` com eles. Ver `.scratch/mcp-token-acesso/spec.md`, seções "Token de acesso pessoal" e "Autenticação em `/mcp`".

**Blocked by:** None - can start immediately.

**Status:** resolved

- [x] A `V13` cria `TB011_TOKEN_ACESSO` e `TB012_TOKEN_ACESSO_ESCOPO`, com teste de migration PostgreSQL real a partir da V12 cobrindo as constraints.
- [x] O módulo `tokenacesso` segue as ADRs 0001, 0012 e 0013, com `CriarTokenAcesso`, `ListarTokensAcesso`, `RevogarTokenAcesso` e `AutenticarTokenAcesso`.
- [x] A verificação de senha é compartilhada com `AutenticarUsuario`, sem duplicar o uso do Argon2 e sem mudar o login.
- [x] Testes cobrem: criação com padrões e com valores explícitos; segredo ausente do banco e da listagem; senha errada; validações; limite de 10 ativos, com revogados e expirados fora da contagem; listagem e situações; revogação, idempotência e `404` para token alheio; isolamento; `401` sem sessão.
- [x] Testes de `/mcp` cobrem: `401` sem credencial, com token desconhecido, expirado, revogado imediatamente após uso, de Usuário inativo, com JWT de sessão em Bearer e com cookie de sessão; sucesso com token válido.
- [x] Um token em `Authorization` não autentica `/api`.
- [x] O último uso é gravado e não é regravado dentro de 5 minutos.
