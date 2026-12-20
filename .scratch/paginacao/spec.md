# Paginacao de listagens

Status: needs-triage

## Contexto

Hoje nenhuma listagem da API e paginada. O `docs/roadmap.md` evita paginacao de proposito: Contas sao listadas "sem paginacao", e a consulta de Transacoes tem intervalo obrigatorio de ate doze meses e "Nao usar paginacao". `GET /api/orcamentos` tambem devolve um array completo, ordenado por nome.

A paginacao foi discutida durante o filtro por mes de Orcamentos (`GET /api/orcamentos?mes=yyyy-MM`) e adiada: cada Usuario costuma ter poucas dezenas de Orcamentos. A sugestao entao discutida foi tamanho padrao 20 e maximo 100. Esta spec registra a pesquisa de padroes para quando alguma listagem crescer.

## Pesquisa de padroes (dezembro de 2026)

### Offset / pagina

- Parametros como `pagina` e `tamanho` (ou `offset` e `limit`). E o modelo mais conhecido e com mais suporte em frameworks e clientes, e permite saltar direto para a pagina N.
- Fica mais lento em tabelas grandes, porque o banco percorre e descarta as linhas anteriores ao offset. Tambem pode repetir ou pular itens quando os dados mudam entre uma pagina e outra.
- O Panache classico ja oferece `PanacheQuery.page(indice, tamanho)` com indice a partir de 0, alem de `hasNextPage()`, `pageCount()` e `count()`.

### Cursor / keyset

- O cliente recebe um token opaco que marca a ultima posicao lida e o envia para obter a proxima pagina. A consulta usa `WHERE (chave_ordenacao, id) > (...)` em vez de offset.
- Mantem desempenho estavel em colecoes grandes e e consistente quando ha insercoes concorrentes. Por outro lado, exige ordenacao deterministica (chave mais desempate por ID) e nao permite saltar para a pagina N.
- A Google AIP-158 padroniza o modelo: `page_size` opcional, um padrao documentado quando ausente ou zero, valores acima do maximo reduzidos ao maximo em vez de rejeitados, `page_token` na requisicao e `next_page_token` na resposta, omitido na ultima pagina. O token deve ser opaco e seguro para URL. A AIP-132 cita maximo de 1000 e um `total_size` opcional.
- Nem JPA nem Hibernate tem keyset nativo pronto. O artigo de Vlad Mihalcea aponta Blaze Persistence. O Quarkus Data Hibernate (antigo "Panache Next") caminha para `Page` e `PageRequest` do Jakarta Data, inclusive com cursor. Confirmar o estado na versao do Quarkus em uso antes de depender disso.

### Onde vao os metadados

- Envelope no corpo, por exemplo `{ itens, proximaPagina, totalItens }`: explicito e facil de documentar no OpenAPI, mas muda o contrato de quem hoje recebe um array.
- Cabecalho `Link` (RFC 8288) com `rel="next"`, `prev`, `first` e `last`, como na API REST do GitHub. O corpo continua sendo um array e a ausencia de `rel="next"` indica o fim. Exige expor o cabecalho no CORS (`Access-Control-Expose-Headers`), e o cliente precisa interpretar o `Link`.
- Links HATEOAS (`self`, `next`, `prev`) no corpo sao recomendados por alguns guias de REST.

### Fontes

- Google AIP-158, Pagination: https://google.aip.dev/158
- Google AIP-132, Standard methods: List: https://google.aip.dev/132
- GitHub REST API, Using pagination: https://docs.github.com/en/rest/using-the-rest-api/using-pagination-in-the-rest-api
- Speakeasy, Pagination best practices: https://www.speakeasy.com/api-design/pagination.md
- APIs You Won't Hate, API design basics: pagination: https://apisyouwonthate.com/blog/api-design-basics-pagination/
- Gusto Embedded, API pagination, offset vs cursor: https://embedded.gusto.com/blog/api-pagination/
- Vlad Mihalcea, Keyset pagination with JPA and Hibernate: https://vladmihalcea.com/keyset-pagination-jpa-hibernate
- Quarkus, Panache Next renamed to Quarkus Data Hibernate: https://quarkus.io/blog/panache-next-renamed-to-quarkus-data/
- Quarkus, Hibernate ORM with Panache: https://quarkus.io/version/3.2/guides/hibernate-orm-panache

## Recomendacao inicial (a validar)

- Comecar pelo modelo de cursor/keyset no estilo AIP-158: `tamanho` opcional, com padrao documentado e reducao ao maximo, `token` opaco na requisicao e `proximoToken` na resposta. E o que escala e se mantem consistente.
- Usar offset somente onde a interface precisar saltar para a pagina N.
- Registrar a escolha em uma ADR, porque passa a ser o padrao de todas as listagens.
- Manter as listagens limitadas por natureza (Contas, Transacoes por intervalo de meses) sem paginacao enquanto o roadmap continuar assim.

## Duvidas em aberto

- Quais endpoints realmente precisam paginar? Candidatos: Orcamentos, Categorias e listagens futuras sem intervalo obrigatorio.
- Envelope no corpo ou cabecalho `Link`? Qualquer um dos dois quebra ou muda o contrato do frontend atual, que espera um array.
- O `totalItens` e necessario? Ele custa um `count` a mais por requisicao.
- Como fica a compatibilidade: versao nova do endpoint, parametro opt-in ou migracao coordenada com o frontend?
