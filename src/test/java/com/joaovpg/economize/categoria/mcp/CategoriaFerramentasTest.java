package com.joaovpg.economize.categoria.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.corpo;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarCategoria;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.encontrar;
import static com.joaovpg.economize.shared.mcp.McpTestes.json;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class CategoriaFerramentasTest {

  @Test
  void listarCategoriasInformaPaiEAtivoSomenteDoUsuario() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var alimentacao = criarCategoria(sessao, "Alimentacao", null);
    var mercado = criarCategoria(sessao, "Mercado", alimentacao);
    var lazer = criarCategoria(sessao, "Lazer", null);
    desativarCategoria(sessao, lazer, "Lazer");
    var sessaoOutro = cadastrarUsuario(email(), "America/Sao_Paulo");
    criarCategoria(sessaoOutro, "Categoria alheia", null);

    try (var cliente = conectar(token.segredo())) {
      var todas = json(chamar(cliente, "listar_categorias", Map.of()));
      assertEquals(3, todas.get("categorias").size());

      var mercadoJson =
          encontrar(todas.get("categorias"), c -> mercado.toString().equals(c.get("id").asText()));
      assertEquals("Mercado", mercadoJson.get("nome").asText());
      assertEquals(alimentacao.toString(), mercadoJson.get("categoriaPaiId").asText());
      assertTrue(mercadoJson.get("ativo").asBoolean());

      var alimentacaoJson =
          encontrar(
              todas.get("categorias"), c -> alimentacao.toString().equals(c.get("id").asText()));
      assertTrue(alimentacaoJson.get("categoriaPaiId").isNull());

      var inativas = json(chamar(cliente, "listar_categorias", corpo("ativo", false)));
      assertEquals(1, inativas.get("categorias").size());
      assertEquals(lazer.toString(), inativas.at("/categorias/0/id").asText());
      assertFalse(inativas.at("/categorias/0/ativo").asBoolean());

      var ativas = json(chamar(cliente, "listar_categorias", corpo("ativo", true)));
      assertEquals(2, ativas.get("categorias").size());
    }
  }

  @Test
  void usuarioSemCategoriasRecebeListaVazia() {
    var token = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      assertEquals(
          0, json(chamar(cliente, "listar_categorias", Map.of())).get("categorias").size());
    }
  }

  private static void desativarCategoria(String sessao, UUID categoriaId, String nome) {
    given()
        .auth()
        .oauth2(sessao)
        .contentType("application/json")
        .body(corpo("nome", nome, "cor", null, "categoriaPaiId", null, "ativo", false))
        .when()
        .put("/api/categorias/{id}", categoriaId)
        .then()
        .statusCode(200);
  }

  private static String email() {
    return "categoria-mcp-" + UUID.randomUUID() + "@example.com";
  }
}
