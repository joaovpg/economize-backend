package com.joaovpg.economize.shared.mcp;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkiverse.mcp.server.ToolResponse;
import io.quarkiverse.mcp.server.test.McpAssured;
import io.quarkiverse.mcp.server.test.McpAssured.McpStreamableTestClient;
import io.vertx.core.MultiMap;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;

/** Helpers dos testes MCP: preparam dados pela API HTTP e chamam as ferramentas via McpAssured. */
public final class McpTestes {
  public static final String SENHA = "senha-segura";
  private static final ObjectMapper JSON =
      new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

  private McpTestes() {}

  public record Token(UUID id, String segredo) {
    @Override
    public String toString() {
      return "Token[id=" + id + ", segredo=***]";
    }
  }

  /** Cadastra o Usuario e devolve o JWT de sessao, usado apenas para preparar dados. */
  public static String cadastrarUsuario(String email, String fuso) {
    return given()
        .contentType("application/json")
        .body(
            Map.of(
                "nome", "Pessoa MCP",
                "email", email,
                "senha", SENHA,
                "timezone", fuso))
        .when()
        .post("/api/autenticacao/cadastro")
        .then()
        .statusCode(201)
        .extract()
        .response()
        .getCookie("economize_token");
  }

  public static Token criarToken(String sessao) {
    var resposta =
        given()
            .auth()
            .oauth2(sessao)
            .contentType("application/json")
            .body(Map.of("nome", "Agente", "senha", SENHA))
            .when()
            .post("/api/tokens-acesso")
            .then()
            .statusCode(201)
            .extract()
            .response();
    return new Token(
        UUID.fromString(resposta.jsonPath().getString("id")),
        resposta.jsonPath().getString("token"));
  }

  /** Corpo JSON que aceita valores nulos, ao contrario de Map.of. */
  public static Map<String, Object> corpo(Object... chavesEValores) {
    var corpo = new LinkedHashMap<String, Object>();
    for (var i = 0; i < chavesEValores.length; i += 2) {
      corpo.put((String) chavesEValores[i], chavesEValores[i + 1]);
    }
    return corpo;
  }

  public static UUID criarConta(String sessao, String nome, BigDecimal saldoInicial, String data) {
    return UUID.fromString(
        given()
            .auth()
            .oauth2(sessao)
            .contentType("application/json")
            .body(
                corpo(
                    "nome", nome,
                    "moeda", "BRL",
                    "saldoInicial", saldoInicial,
                    "dataSaldoInicial", data))
            .when()
            .post("/api/contas")
            .then()
            .statusCode(201)
            .extract()
            .path("id"));
  }

  public static UUID criarCategoria(String sessao, String nome, UUID categoriaPaiId) {
    return UUID.fromString(
        given()
            .auth()
            .oauth2(sessao)
            .contentType("application/json")
            .body(
                corpo(
                    "nome",
                    nome,
                    "cor",
                    null,
                    "categoriaPaiId",
                    categoriaPaiId == null ? null : categoriaPaiId.toString()))
            .when()
            .post("/api/categorias")
            .then()
            .statusCode(201)
            .extract()
            .path("id"));
  }

  /** Cria uma transacao pela API com o corpo informado. */
  public static void criarTransacao(String sessao, Map<String, Object> corpo) {
    given()
        .auth()
        .oauth2(sessao)
        .contentType("application/json")
        .body(corpo)
        .when()
        .post("/api/transacoes")
        .then()
        .statusCode(201);
  }

  /** Lanca uma transacao unica (sem recorrencia) pela API. */
  public static void lancar(
      String sessao,
      UUID contaId,
      UUID categoriaId,
      String tipo,
      String situacao,
      String descricao,
      BigDecimal valor,
      String data) {
    criarTransacao(
        sessao,
        corpo(
            "contaId", contaId.toString(),
            "categoriaId", categoriaId == null ? null : categoriaId.toString(),
            "situacao", situacao,
            "tipo", tipo,
            "descricao", descricao,
            "observacoes", null,
            "valor", valor,
            "dataFinanceira", data,
            "repeticao", null));
  }

  public static void criarTransferencia(
      String sessao,
      UUID contaOrigemId,
      UUID contaDestinoId,
      String situacao,
      BigDecimal valor,
      String data) {
    given()
        .auth()
        .oauth2(sessao)
        .contentType("application/json")
        .body(
            corpo(
                "contaOrigemId",
                contaOrigemId.toString(),
                "contaDestinoId",
                contaDestinoId.toString(),
                "situacao",
                situacao,
                "descricao",
                "Transferencia",
                "valor",
                valor,
                "dataFinanceira",
                data))
        .when()
        .post("/api/transferencias")
        .then()
        .statusCode(201);
  }

  public static UUID criarOrcamento(
      String sessao, String nome, BigDecimal limite, String mesInicial, UUID... categorias) {
    return UUID.fromString(
        given()
            .auth()
            .oauth2(sessao)
            .contentType("application/json")
            .body(
                corpo(
                    "nome", nome,
                    "valorLimite", limite,
                    "mesesPorPeriodo", 1,
                    "mesInicial", mesInicial,
                    "categoriaIds", Arrays.stream(categorias).map(UUID::toString).toList()))
            .when()
            .post("/api/orcamentos")
            .then()
            .statusCode(201)
            .extract()
            .path("id"));
  }

  public static McpStreamableTestClient conectar(String segredo) {
    return McpAssured.newStreamableClient()
        .setAdditionalHeaders(mensagem -> cabecalhos(segredo))
        .build()
        .connect();
  }

  public static McpStreamableTestClient conectarSemEstado(String segredo) {
    return McpAssured.newStreamableClient()
        .setStateless()
        .setAdditionalHeaders(mensagem -> cabecalhos(segredo))
        .build()
        .connect();
  }

  public static MultiMap cabecalhos(String segredo) {
    return MultiMap.caseInsensitiveMultiMap().add("Authorization", "Bearer " + segredo);
  }

  /** Chama uma ferramenta e devolve a resposta; falhas de protocolo quebram o teste. */
  public static ToolResponse chamar(
      McpStreamableTestClient cliente, String ferramenta, Map<String, Object> argumentos) {
    var resposta = new AtomicReference<ToolResponse>();
    cliente.when().toolsCall(ferramenta, argumentos, resposta::set).thenAssertResults();
    return resposta.get();
  }

  public static String texto(ToolResponse resposta) {
    return resposta.firstContent().asText().text();
  }

  /**
   * Conteudo JSON da resposta. Numeros decimais viram BigDecimal com a escala do texto, para
   * conferir os valores com quatro casas.
   */
  public static JsonNode json(ToolResponse resposta) {
    assertFalse(resposta.isError(), () -> texto(resposta));
    try {
      return JSON.readTree(texto(resposta));
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Resposta da ferramenta nao e JSON", exception);
    }
  }

  /** Confere um valor monetario pela grandeza, ignorando a escala do texto. */
  public static void assertValor(String esperado, JsonNode valor) {
    assertEquals(
        0,
        new BigDecimal(esperado).compareTo(valor.decimalValue()),
        () -> "esperado " + esperado + " mas veio " + valor);
  }

  /** Primeiro elemento do array que satisfaz o predicado; falha se nao existir. */
  public static JsonNode encontrar(JsonNode lista, Predicate<JsonNode> predicado) {
    return StreamSupport.stream(lista.spliterator(), false)
        .filter(predicado)
        .findFirst()
        .orElseThrow(() -> new AssertionError("Elemento nao encontrado em " + lista));
  }
}
