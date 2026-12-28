package com.joaovpg.economize.tokenacesso;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class TokenAcessoResourceTest {
  private static final String SENHA = "senha-segura";
  private static final String BASE = "/api/tokens-acesso";

  @Inject UsuarioRepository usuarioRepository;
  @Inject AgroalDataSource dataSource;

  private String email;
  private String outroEmail;

  @BeforeEach
  void prepararUsuarios() {
    email = "token-" + UUID.randomUUID() + "@example.com";
    outroEmail = "token-outro-" + UUID.randomUUID() + "@example.com";
    criarUsuario(email);
    criarUsuario(outroEmail);
  }

  @Test
  void criaTokenComPadroesEDevolveOSegredoApenasNaResposta() {
    var sessao = autenticar(email);
    var antes = Instant.now();

    var resposta =
        criar(sessao, corpo("Agente", SENHA, null, null))
            .statusCode(201)
            .header("Cache-Control", "no-store")
            .body("token", matchesPattern("economize_pat_[A-Za-z0-9_-]{43}"))
            .body("nome", equalTo("Agente"))
            .body("escopos", equalTo(List.of("financas:leitura")))
            .body("situacao", equalTo("ATIVO"))
            .body("revogadoEm", nullValue())
            .body("ultimoUsoEm", nullValue())
            .extract()
            .response();

    var segredo = resposta.jsonPath().getString("token");
    assertEquals(
        segredo.substring(segredo.length() - 4), resposta.jsonPath().getString("finalToken"));
    assertDentroDe(
        Instant.parse(resposta.jsonPath().getString("expiraEm")),
        antes.plus(Duration.ofDays(90)),
        "expiracao padrao de 90 dias");
  }

  @Test
  void criaTokenComValoresExplicitos() {
    var sessao = autenticar(email);
    var antes = Instant.now();

    var resposta =
        criar(sessao, corpo("Planilha", SENHA, 30, List.of("financas:leitura")))
            .statusCode(201)
            .body("escopos", equalTo(List.of("financas:leitura")))
            .extract()
            .response();

    assertDentroDe(
        Instant.parse(resposta.jsonPath().getString("expiraEm")),
        antes.plus(Duration.ofDays(30)),
        "expiracao de 30 dias informada");
  }

  @Test
  void segredoNaoEhPersistidoNemListado() throws Exception {
    var sessao = autenticar(email);
    var resposta =
        criar(sessao, corpo("Agente", SENHA, null, null)).statusCode(201).extract().response();
    var segredo = resposta.jsonPath().getString("token");
    var id = UUID.fromString(resposta.jsonPath().getString("id"));

    var hashGuardado =
        consultaTexto("SELECT STR_HASH FROM TB011_TOKEN_ACESSO WHERE ID_REGISTRO = ?", id);
    var linhaCompleta =
        consultaTexto(
            "SELECT row_to_json(t)::text FROM TB011_TOKEN_ACESSO t WHERE ID_REGISTRO = ?", id);
    assertEquals(sha256(segredo), hashGuardado, "a base deve guardar apenas o SHA-256 do segredo");
    assertFalse(linhaCompleta.contains(segredo), "o segredo em texto claro nao pode estar na base");

    var listagem = given().auth().oauth2(sessao).when().get(BASE).then().statusCode(200);
    listagem.body("[0]", not(hasKey("token")));
    assertFalse(listagem.extract().asString().contains(segredo), "a listagem nao expoe o segredo");
  }

  @Test
  void senhaIncorretaRetorna422SemCriarToken() {
    var sessao = autenticar(email);

    criar(sessao, corpo("Agente", "senha-errada", null, null))
        .statusCode(422)
        .body("type", equalTo("urn:economize:problem:SENHA_INCORRETA"));

    listar(sessao).body("size()", equalTo(0));
  }

  @Test
  void rejeitaEntradasInvalidas() {
    var sessao = autenticar(email);

    criar(sessao, corpo("   ", SENHA, null, null))
        .statusCode(400)
        .body("type", equalTo("urn:economize:problem:DADOS_INVALIDOS"));
    criar(sessao, corpo("n".repeat(121), SENHA, null, null)).statusCode(400);
    criar(sessao, corpo("Agente", "", null, null)).statusCode(400);
    criar(sessao, corpo("Agente", SENHA, 0, null)).statusCode(400);
    criar(sessao, corpo("Agente", SENHA, 366, null)).statusCode(400);
    criar(sessao, corpo("Agente", SENHA, null, List.of())).statusCode(400);
    criar(sessao, corpo("Agente", SENHA, null, List.of("financas:escrita")))
        .statusCode(400)
        .body("type", equalTo("urn:economize:problem:DADOS_INVALIDOS"));

    listar(sessao).body("size()", equalTo(0));
  }

  @Test
  void limiteDeDezTokensAtivosBloqueiaOExcedente() {
    var sessao = autenticar(email);
    for (var i = 0; i < 10; i++) {
      criar(sessao, corpo("Token " + i, SENHA, null, null)).statusCode(201);
    }

    criar(sessao, corpo("Excedente", SENHA, null, null))
        .statusCode(422)
        .body("type", equalTo("urn:economize:problem:LIMITE_TOKENS_ATIVOS"));
  }

  @Test
  void criacoesSimultaneasNaoUltrapassamOLimite() {
    var sessao = autenticar(email);
    var respostas = new ArrayList<CompletableFuture<Integer>>();
    try (var executor = Executors.newFixedThreadPool(15)) {
      for (var i = 0; i < 15; i++) {
        var corpo = corpo("Simultaneo " + i, SENHA, null, null);
        respostas.add(
            CompletableFuture.supplyAsync(
                () -> criar(sessao, corpo).extract().statusCode(), executor));
      }
    }

    var codigos = respostas.stream().map(CompletableFuture::join).toList();
    assertEquals(10, codigos.stream().filter(codigo -> codigo == 201).count());
    assertEquals(5, codigos.stream().filter(codigo -> codigo == 422).count());
  }

  @Test
  void revogadosEExpiradosNaoContamNoLimite() {
    var sessao = autenticar(email);
    var ids = new ArrayList<String>();
    for (var i = 0; i < 10; i++) {
      ids.add(criarId(sessao, corpo("Token " + i, SENHA, null, null)));
    }
    for (var i = 0; i < 3; i++) {
      expirarNoBanco(UUID.fromString(ids.get(i)));
    }
    for (var i = 3; i < 5; i++) {
      revogar(sessao, ids.get(i)).statusCode(204);
    }

    for (var i = 0; i < 5; i++) {
      criar(sessao, corpo("Novo " + i, SENHA, null, null)).statusCode(201);
    }
    criar(sessao, corpo("Excedente", SENHA, null, null))
        .statusCode(422)
        .body("type", equalTo("urn:economize:problem:LIMITE_TOKENS_ATIVOS"));
  }

  @Test
  void listaDoMaisRecenteAoMaisAntigoIncluindoSituacoes() {
    var sessao = autenticar(email);
    criar(sessao, corpo("Ativo", SENHA, null, null)).statusCode(201);
    var revogado = criarId(sessao, corpo("Revogado", SENHA, null, null));
    var expirado = criarId(sessao, corpo("Expirado", SENHA, null, null));
    var expiradoERevogado = criarId(sessao, corpo("Expirado e revogado", SENHA, null, null));
    // A ordem e checada antes de recuar datas no banco, pois expirarNoBanco altera criadoEm.
    listar(sessao)
        .body("nome", equalTo(List.of("Expirado e revogado", "Expirado", "Revogado", "Ativo")));

    revogar(sessao, revogado).statusCode(204);
    expirarNoBanco(UUID.fromString(expirado));
    expirarNoBanco(UUID.fromString(expiradoERevogado));
    revogar(sessao, expiradoERevogado).statusCode(204);

    listar(sessao)
        .body("find { it.nome == 'Ativo' }.situacao", equalTo("ATIVO"))
        .body("find { it.nome == 'Ativo' }.revogadoEm", nullValue())
        .body("find { it.nome == 'Revogado' }.situacao", equalTo("REVOGADO"))
        .body("find { it.nome == 'Revogado' }.revogadoEm", notNullValue())
        .body("find { it.nome == 'Expirado' }.situacao", equalTo("EXPIRADO"))
        .body("find { it.nome == 'Expirado e revogado' }.situacao", equalTo("REVOGADO"));
  }

  @Test
  void revogacaoEIdempotenteEPreservaAPrimeiraData() {
    var sessao = autenticar(email);
    var id = criarId(sessao, corpo("Agente", SENHA, null, null));

    revogar(sessao, id).statusCode(204);
    var primeiraData =
        listar(sessao).extract().path("find { it.id == '%s' }.revogadoEm".formatted(id));
    revogar(sessao, id).statusCode(204);

    listar(sessao)
        .body("find { it.id == '%s' }.situacao".formatted(id), equalTo("REVOGADO"))
        .body("find { it.id == '%s' }.revogadoEm".formatted(id), equalTo(primeiraData));
  }

  @Test
  void tokenDeOutroUsuarioOuInexistenteRetorna404SemAlteralo() {
    var sessaoOutro = autenticar(outroEmail);
    var idAlheio = criarId(sessaoOutro, corpo("Alheio", SENHA, null, null));
    var sessao = autenticar(email);

    revogar(sessao, idAlheio)
        .statusCode(404)
        .body("type", equalTo("urn:economize:problem:RECURSO_NAO_ENCONTRADO"));
    revogar(sessao, UUID.randomUUID().toString()).statusCode(404);

    listar(sessaoOutro)
        .body("find { it.id == '%s' }.situacao".formatted(idAlheio), equalTo("ATIVO"));
  }

  @Test
  void listagemNaoMostraTokensDeOutroUsuario() {
    criar(autenticar(outroEmail), corpo("Privado", SENHA, null, null)).statusCode(201);
    var sessao = autenticar(email);
    criar(sessao, corpo("Meu", SENHA, null, null)).statusCode(201);

    listar(sessao).body("nome", equalTo(List.of("Meu")));
  }

  @Test
  void endpointsExigemSessao() {
    given().when().get(BASE).then().statusCode(401);
    given()
        .contentType("application/json")
        .body(corpo("Agente", SENHA, null, null))
        .when()
        .post(BASE)
        .then()
        .statusCode(401);
    given().when().delete(BASE + "/" + UUID.randomUUID()).then().statusCode(401);
  }

  @Test
  void criacaoPorCookieDeSessaoExigeCsrf() {
    var login = login(email);
    var sessao = login.getCookie("economize_token");
    var csrf = login.getCookie("economize_csrf");

    given()
        .cookie("economize_token", sessao)
        .contentType("application/json")
        .body(corpo("Sem CSRF", SENHA, null, null))
        .when()
        .post(BASE)
        .then()
        .statusCode(403)
        .body("type", equalTo("urn:economize:problem:CSRF_TOKEN_INVALIDO"));

    given()
        .cookie("economize_token", sessao)
        .cookie("economize_csrf", csrf)
        .header("X-CSRF-Token", csrf)
        .contentType("application/json")
        .body(corpo("Com CSRF", SENHA, null, null))
        .when()
        .post(BASE)
        .then()
        .statusCode(201);
  }

  /** A verificacao de senha compartilhada com o login continua recusando senha errada. */
  @Test
  void loginRecusaSenhaErradaEAceitaACorreta() {
    given()
        .contentType("application/json")
        .body("{\"email\":\"%s\",\"senha\":\"senha-errada\"}".formatted(email))
        .when()
        .post("/api/autenticacao/login")
        .then()
        .statusCode(401)
        .body("type", equalTo("urn:economize:problem:CREDENCIAIS_INVALIDAS"));

    assertFalse(login(email).getCookie("economize_token").isBlank());
  }

  private ValidatableResponse criar(String sessao, String corpo) {
    return given()
        .auth()
        .oauth2(sessao)
        .contentType("application/json")
        .body(corpo)
        .when()
        .post(BASE)
        .then();
  }

  private String criarId(String sessao, String corpo) {
    return criar(sessao, corpo).statusCode(201).extract().path("id");
  }

  private ValidatableResponse listar(String sessao) {
    return given().auth().oauth2(sessao).when().get(BASE).then().statusCode(200);
  }

  private ValidatableResponse revogar(String sessao, String id) {
    return given().auth().oauth2(sessao).when().delete(BASE + "/" + id).then();
  }

  private static String corpo(String nome, String senha, Integer dias, List<String> escopos) {
    var partes = new ArrayList<String>();
    partes.add("\"nome\":\"" + nome + "\"");
    partes.add("\"senha\":\"" + senha + "\"");
    if (dias != null) {
      partes.add("\"diasValidade\":" + dias);
    }
    if (escopos != null) {
      var valores = escopos.stream().map(escopo -> "\"" + escopo + "\"").toList();
      partes.add("\"escopos\":[" + String.join(",", valores) + "]");
    }
    return "{" + String.join(",", partes) + "}";
  }

  private static void assertDentroDe(Instant obtido, Instant esperado, String descricao) {
    var tolerancia = Duration.ofMinutes(1);
    assertTrue(
        !obtido.isBefore(esperado.minus(tolerancia)) && !obtido.isAfter(esperado.plus(tolerancia)),
        descricao + ", mas foi " + obtido);
  }

  /** Recua criacao e expiracao no banco, mantendo a regra expiracao posterior a criacao. */
  private void expirarNoBanco(UUID tokenId) {
    var agora = Instant.now();
    executar(
        "UPDATE TB011_TOKEN_ACESSO SET DHR_CRIACAO = ?, DHR_EXPIRACAO = ? WHERE ID_REGISTRO = ?",
        agora.minus(Duration.ofDays(2)),
        agora.minus(Duration.ofDays(1)),
        tokenId);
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

  private String consultaTexto(String sql, UUID id) throws SQLException {
    try (var connection = dataSource.getConnection();
        var statement = connection.prepareStatement(sql)) {
      statement.setObject(1, id);
      try (ResultSet resultado = statement.executeQuery()) {
        resultado.next();
        return resultado.getString(1);
      }
    }
  }

  private static String sha256(String valor) throws Exception {
    var digest = MessageDigest.getInstance("SHA-256");
    return HexFormat.of().formatHex(digest.digest(valor.getBytes(StandardCharsets.UTF_8)));
  }

  private void criarUsuario(String emailUsuario) {
    QuarkusTransaction.requiringNew()
        .run(
            () -> {
              var usuario = new Usuario();
              usuario.setNome("Pessoa de teste");
              usuario.setEmail(emailUsuario);
              usuario.setSenhaHash(Argon2Factory.create().hash(2, 19_456, 1, SENHA.toCharArray()));
              usuario.setTimezone("America/Sao_Paulo");
              usuario.setAtivo(true);
              usuarioRepository.persist(usuario);
            });
  }

  private String autenticar(String emailUsuario) {
    return login(emailUsuario).getCookie("economize_token");
  }

  private Response login(String emailUsuario) {
    return given()
        .contentType("application/json")
        .body("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(emailUsuario, SENHA))
        .when()
        .post("/api/autenticacao/login")
        .then()
        .statusCode(200)
        .extract()
        .response();
  }
}
