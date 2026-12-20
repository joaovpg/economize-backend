package com.joaovpg.economize.orcamento;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTest;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Garante que o OpenAPI publica as operações de Orçamentos agrupadas na tag "Orçamentos". */
@QuarkusTest
class OrcamentoOpenApiTest {
  private static final String TAG = "Orçamentos";

  @Test
  void openApiDeclaraATagDeOrcamentosComDescricao() {
    var tag =
        lista(openApi().get("tags")).stream()
            .map(OrcamentoOpenApiTest::mapa)
            .filter(item -> TAG.equals(item.get("name")))
            .findFirst()
            .orElseThrow(() -> new AssertionError("tag " + TAG + " ausente"));

    var descricao = (String) tag.get("description");
    assertNotNull(descricao);
    assertTrue(descricao.toLowerCase(Locale.ROOT).contains("limite"), descricao);
  }

  @Test
  void todasAsOperacoesDeOrcamentosUsamATagDeOrcamentos() {
    var paths = mapa(openApi().get("paths"));
    var esperadas =
        Map.of(
            "/api/orcamentos", List.of("get", "post"),
            "/api/orcamentos/{orcamentoId}", List.of("get", "put", "delete"),
            "/api/orcamentos/{orcamentoId}/periodos", List.of("get"));

    esperadas.forEach(
        (caminho, metodos) -> {
          var item = mapa(paths.get(caminho));
          for (var metodo : metodos) {
            var operacao = mapa(item.get(metodo));
            assertEquals(List.of(TAG), lista(operacao.get("tags")), metodo + " " + caminho);
          }
        });
  }

  @Test
  void listagemDeclaraOParametroMesComoQueryOpcional() {
    var listagem = mapa(mapa(mapa(openApi().get("paths")).get("/api/orcamentos")).get("get"));
    var mes =
        lista(listagem.get("parameters")).stream()
            .map(OrcamentoOpenApiTest::mapa)
            .filter(parametro -> "mes".equals(parametro.get("name")))
            .findFirst()
            .orElseThrow(() -> new AssertionError("parametro mes ausente"));

    assertEquals("query", mes.get("in"));
    assertFalse(Boolean.TRUE.equals(mes.get("required")));
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> mapa(Object valor) {
    assertNotNull(valor);
    return (Map<String, Object>) valor;
  }

  private static List<?> lista(Object valor) {
    assertNotNull(valor);
    return (List<?>) valor;
  }

  private static Map<String, Object> openApi() {
    return mapa(
        given()
            .accept("application/json")
            .when()
            .get("/q/openapi?format=JSON")
            .then()
            .statusCode(200)
            .extract()
            .as(Map.class));
  }
}
