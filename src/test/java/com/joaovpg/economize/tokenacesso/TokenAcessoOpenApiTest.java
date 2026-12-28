package com.joaovpg.economize.tokenacesso;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.quarkus.test.junit.QuarkusTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Garante que o contrato publica as operacoes de Tokens de acesso com nomes e tag estaveis. */
@QuarkusTest
class TokenAcessoOpenApiTest {
  private static final String TAG = "Tokens de acesso";

  @Test
  void operacoesDeTokensPublicamOperationIdETag() {
    var paths = mapa(openApi().get("paths"));

    assertOperacao(paths, "/api/tokens-acesso", "post", "criarTokenAcesso");
    assertOperacao(paths, "/api/tokens-acesso", "get", "listarTokensAcesso");
    assertOperacao(paths, "/api/tokens-acesso/{tokenId}", "delete", "revogarTokenAcesso");
  }

  private static void assertOperacao(
      Map<String, Object> paths, String caminho, String metodo, String operationId) {
    var operacao = mapa(mapa(paths.get(caminho)).get(metodo));
    assertEquals(operationId, operacao.get("operationId"), metodo + " " + caminho);
    assertEquals(List.of(TAG), lista(operacao.get("tags")), metodo + " " + caminho);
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
