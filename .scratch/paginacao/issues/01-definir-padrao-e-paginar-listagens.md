# 01 - Definir o padrao de paginacao e aplicar nas listagens que precisarem

**What to build:** decidir o padrao de paginacao da API a partir da pesquisa em `.scratch/paginacao/spec.md`, registra-lo em uma ADR e aplica-lo nos endpoints escolhidos, comecando por `GET /api/orcamentos` se ainda fizer sentido.

**Blocked by:** None - can start immediately.

**Status:** needs-triage

- [ ] Decidir os endpoints que serao paginados e justificar os que continuam sem paginacao (Contas e Transacoes por intervalo, segundo o roadmap).
- [ ] Escolher o modelo (cursor/keyset ou offset), o lugar dos metadados (envelope ou cabecalho `Link`), o tamanho padrao e o maximo, e se havera `totalItens`.
- [ ] Registrar a decisao em uma ADR em `docs/adr/` e atualizar `docs/roadmap.md`.
- [ ] Definir a estrategia de compatibilidade com o frontend (`economize-frontend`, que hoje espera um array em `GET /api/orcamentos`).
- [ ] Implementar com ordenacao deterministica (chave mais desempate por ID), restrita ao Usuario autenticado, e com o filtro `mes` de Orcamentos funcionando junto da paginacao.
- [ ] Documentar os parametros e a resposta no OpenAPI.
- [ ] Testes HTTP para primeira pagina, proxima pagina, ultima pagina, tamanho acima do maximo, token ou pagina invalidos e isolamento entre Usuarios.
- [ ] `.\mvnw.cmd verify -B` e aprovado.

## Comments
