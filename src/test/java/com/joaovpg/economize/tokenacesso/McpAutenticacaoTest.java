package com.joaovpg.economize.tokenacesso;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.joaovpg.economize.usuario.Usuario;
import com.joaovpg.economize.usuario.UsuarioRepository;
import de.mkammerer.argon2.Argon2Factory;
import io.agroal.api.AgroalDataSource;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class McpAutenticacaoTest {
  private static final String SENHA = "senha-segura";
  private static final String INITIALIZE =
      """
      {"jsonrpc":"2.0","id":1,"method":"initialize",
       "params":{"protocolVersion":"2025-03-26","capabilities":{},
                 "clientInfo":{"name":"teste","version":"1"}}}
      """;

  @Inject UsuarioRepository usuarioRepository;
  @Inject AgroalDataSource dataSource;

  private String email;

  @BeforeEach
  void prepararUsuario() {
    email = "mcp-" + UUID.randomUUID() + "@example.com";
    QuarkusTransaction.requiringNew()
        .run(
            () -> {
              var usuario = new Usuario();
              usuario.setNome("Pessoa MCP");
              usuario.setEmail(email);
              usuario.setSenhaHash(Argon2Factory.create().hash(2, 19_456, 1, SENHA.toCharArray()));
              usuario.setTimezone("America/Sao_Paulo");
              usuario.setAtivo(true);
              usuarioRepository.persist(usuario);
            });
  }

  @Test
  void semCredencialRetorna401ComDesafioBearerQueChegaAoCliente() {
    initialize(null).statusCode(401).header("WWW-Authenticate", equalTo("Bearer"));
  }

  @Test
  void tokenDesconhecidoRetorna401() {
    initialize("economize_pat_" + "x".repeat(43))
        .statusCode(401)
        .header("WWW-Authenticate", equalTo("Bearer"))
        .body(emptyString());
  }

  @Test
  void esquemaBearerNaoDiferenciaMaiusculas() {
    given()
        .header("Accept", "application/json, text/event-stream")
        .header("Authorization", "bearer " + criarToken().segredo())
        .contentType("application/json")
        .body(INITIALIZE)
        .when()
        .post("/mcp")
        .then()
        .statusCode(200);
  }

  @Test
  void tokenValidoAutenticaAsRequisicoesMcp() {
    var token = criarToken();

    initialize(token.segredo()).statusCode(200).body(containsString("protocolVersion"));
  }

  @Test
  void tokenExpiradoRetorna401() {
    var token = criarToken();
    var agora = Instant.now();
    executar(
        "UPDATE TB011_TOKEN_ACESSO SET DHR_CRIACAO = ?, DHR_EXPIRACAO = ? WHERE ID_REGISTRO = ?",
        agora.minus(Duration.ofDays(2)),
        agora.minus(Duration.ofDays(1)),
        token.id());

    initialize(token.segredo()).statusCode(401);
  }

  @Test
  void tokenRevogadoRetorna401ImediatamenteAposUso() {
    var token = criarToken();
    initialize(token.segredo()).statusCode(200);

    revogar(token.id()).statusCode(204);

    initialize(token.segredo()).statusCode(401);
  }

  @Test
  void usuarioInativoRetorna401() {
    var token = criarToken();
    executar("UPDATE TB001_USUARIO SET BOL_ATIVO = FALSE WHERE STR_EMAIL = ?", email);

    initialize(token.segredo()).statusCode(401);
  }

  @Test
  void jwtDeSessaoEmBearerRetorna401() {
    initialize(sessao()).statusCode(401).header("WWW-Authenticate", equalTo("Bearer"));
  }

  @Test
  void cookieDeSessaoRetorna401() {
    given()
        .cookie("economize_token", sessao())
        .header("Accept", "application/json, text/event-stream")
        .contentType("application/json")
        .body(INITIALIZE)
        .when()
        .post("/mcp")
        .then()
        .statusCode(401)
        .header("WWW-Authenticate", equalTo("Bearer"));
  }

  @Test
  void tokenDeAcessoNaoAutenticaAApi() {
    var token = criarToken();

    given()
        .header("Authorization", "Bearer " + token.segredo())
        .when()
        .get("/api/tokens-acesso")
        .then()
        .statusCode(401);
    given()
        .header("Authorization", "Bearer " + token.segredo())
        .when()
        .get("/api/orcamentos")
        .then()
        .statusCode(401);
  }

  @Test
  void ultimoUsoEGravadoSemRegravarDentroDeCincoMinutos() throws SQLException {
    var token = criarToken();
    initialize(token.segredo()).statusCode(200);
    var primeiroUso = leituraDeUso(token.id());
    assertNotNull(primeiroUso.instante(), "o primeiro uso deve ser gravado");

    executar(
        "UPDATE TB011_TOKEN_ACESSO SET DHR_ULTIMO_USO = ? WHERE ID_REGISTRO = ?",
        Instant.now().minus(Duration.ofMinutes(1)),
        token.id());
    var antes = leituraDeUso(token.id());
    initialize(token.segredo()).statusCode(200);
    var depois = leituraDeUso(token.id());
    assertEquals(antes.instante(), depois.instante(), "dentro de 5 minutos o uso nao e regravado");
    assertEquals(antes.versao(), depois.versao(), "o uso nao altera VER_REGISTRO");

    executar(
        "UPDATE TB011_TOKEN_ACESSO SET DHR_ULTIMO_USO = ? WHERE ID_REGISTRO = ?",
        Instant.now().minus(Duration.ofMinutes(10)),
        token.id());
    var antesDeRegravar = leituraDeUso(token.id());
    initialize(token.segredo()).statusCode(200);
    var regravado = leituraDeUso(token.id());
    assertNotEquals(
        antesDeRegravar.instante(), regravado.instante(), "apos 5 minutos regrava o uso");
    assertTrue(regravado.instante().isAfter(Instant.now().minus(Duration.ofMinutes(1))));
    assertEquals(antesDeRegravar.versao(), regravado.versao(), "o uso nao altera VER_REGISTRO");
  }

  private ValidatableResponse initialize(String segredo) {
    var requisicao =
        given()
            .header("Accept", "application/json, text/event-stream")
            .contentType("application/json")
            .body(INITIALIZE);
    if (segredo != null) {
      requisicao = requisicao.header("Authorization", "Bearer " + segredo);
    }
    return requisicao.when().post("/mcp").then();
  }

  private TokenCriado criarToken() {
    Response resposta =
        given()
            .auth()
            .oauth2(sessao())
            .contentType("application/json")
            .body("{\"nome\":\"Agente\",\"senha\":\"%s\"}".formatted(SENHA))
            .when()
            .post("/api/tokens-acesso")
            .then()
            .statusCode(201)
            .extract()
            .response();
    return new TokenCriado(
        UUID.fromString(resposta.jsonPath().getString("id")),
        resposta.jsonPath().getString("token"));
  }

  private ValidatableResponse revogar(UUID tokenId) {
    return given().auth().oauth2(sessao()).when().delete("/api/tokens-acesso/" + tokenId).then();
  }

  private String sessao() {
    return given()
        .contentType("application/json")
        .body("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, SENHA))
        .when()
        .post("/api/autenticacao/login")
        .then()
        .statusCode(200)
        .extract()
        .cookie("economize_token");
  }

  private record Uso(Instant instante, long versao) {}

  private Uso leituraDeUso(UUID tokenId) throws SQLException {
    try (var connection = dataSource.getConnection();
        var statement =
            connection.prepareStatement(
                "SELECT DHR_ULTIMO_USO, VER_REGISTRO FROM TB011_TOKEN_ACESSO WHERE ID_REGISTRO"
                    + " = ?")) {
      statement.setObject(1, tokenId);
      try (ResultSet resultado = statement.executeQuery()) {
        resultado.next();
        var timestamp = resultado.getTimestamp(1);
        return new Uso(timestamp == null ? null : timestamp.toInstant(), resultado.getLong(2));
      }
    }
  }

  private void executar(String sql, Object... parametros) {
    try (var connection = dataSource.getConnection();
        var statement = connection.prepareStatement(sql)) {
      for (var i = 0; i < parametros.length; i++) {
        if (parametros[i] instanceof Instant instante) {
          statement.setTimestamp(i + 1, Timestamp.from(instante));
        } else {
          statement.setObject(i + 1, parametros[i]);
        }
      }
      statement.executeUpdate();
    } catch (SQLException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private record TokenCriado(UUID id, String segredo) {
    @Override
    public String toString() {
      return "TokenCriado[id=" + id + ", segredo=***]";
    }
  }
}
