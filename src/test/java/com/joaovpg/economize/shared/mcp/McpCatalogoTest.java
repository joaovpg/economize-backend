package com.joaovpg.economize.shared.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkiverse.mcp.server.test.McpAssured.ToolInfo;
import io.quarkiverse.mcp.server.test.McpAssured.ToolsPage;
import io.quarkus.test.junit.QuarkusTest;
import io.vertx.core.json.JsonArray;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Confere o catalogo publicado em tools/list: nomes, anotacoes e parametros opcionais. */
@QuarkusTest
class McpCatalogoTest {
  private static final Set<String> FERRAMENTAS =
      Set.of(
          "listar_contas",
          "consultar_saldos",
          "listar_categorias",
          "consultar_transacoes",
          "resumir_transacoes",
          "listar_orcamentos",
          "consultar_periodos_orcamento");

  @Test
  void catalogoTemAsSeteFerramentasSomenteLeitura() {
    var token = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      var pagina = new AtomicReference<ToolsPage>();
      cliente.when().toolsList(pagina::set).thenAssertResults();
      var ferramentas = pagina.get().tools();

      assertEquals(
          FERRAMENTAS, ferramentas.stream().map(ToolInfo::name).collect(Collectors.toSet()));
      for (var ferramenta : ferramentas) {
        assertFalse(
            ferramenta.description() == null || ferramenta.description().isBlank(),
            ferramenta.name());
        var anotacoes = ferramenta.annotations().orElse(null);
        assertNotNull(anotacoes, ferramenta.name());
        assertTrue(anotacoes.readOnlyHint(), ferramenta.name());
        assertFalse(anotacoes.destructiveHint(), ferramenta.name());
        assertTrue(anotacoes.idempotentHint(), ferramenta.name());
        assertFalse(anotacoes.openWorldHint(), ferramenta.name());
        var propriedades = ferramenta.inputSchema().getJsonObject("properties");
        assertFalse(propriedades.containsKey("usuarioId"), ferramenta.name());
        assertFalse(propriedades.containsKey("token"), ferramenta.name());
      }
    }
  }

  @Test
  void parametrosOpcionaisNaoAparecemComoObrigatorios() {
    var token = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      var pagina = new AtomicReference<ToolsPage>();
      cliente.when().toolsList(pagina::set).thenAssertResults();
      var ferramentas = pagina.get();

      assertEquals(Set.of(), obrigatorios(ferramentas.findByName("listar_contas")));
      assertEquals(Set.of(), obrigatorios(ferramentas.findByName("consultar_saldos")));
      assertEquals(Set.of(), obrigatorios(ferramentas.findByName("consultar_transacoes")));
      assertEquals(Set.of(), obrigatorios(ferramentas.findByName("resumir_transacoes")));
      assertEquals(Set.of(), obrigatorios(ferramentas.findByName("listar_orcamentos")));
      assertEquals(
          Set.of("orcamentoId"),
          obrigatorios(ferramentas.findByName("consultar_periodos_orcamento")));
    }
  }

  private static Set<String> obrigatorios(ToolInfo ferramenta) {
    JsonArray required = ferramenta.inputSchema().getJsonArray("required");
    if (required == null) {
      return Set.of();
    }
    return required.stream().map(Object::toString).collect(Collectors.toSet());
  }

  private static String email() {
    return "catalogo-mcp-" + UUID.randomUUID() + "@example.com";
  }
}
