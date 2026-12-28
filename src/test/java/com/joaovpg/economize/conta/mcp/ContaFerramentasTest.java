package com.joaovpg.economize.conta.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.corpo;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarConta;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.json;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTest;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ContaFerramentasTest {

  @Test
  void listarContasDevolveSomenteContasDoUsuarioAutenticado() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var conta = criarConta(sessao, "Nubank", new BigDecimal("100.00"), "2026-01-01");
    var sessaoOutro = cadastrarUsuario(email(), "America/Sao_Paulo");
    criarConta(sessaoOutro, "Conta alheia", BigDecimal.ZERO, "2026-01-01");

    try (var cliente = conectar(token.segredo())) {
      var json = json(chamar(cliente, "listar_contas", Map.of()));

      assertEquals(1, json.get("contas").size());
      assertEquals(conta.toString(), json.at("/contas/0/id").asText());
      assertEquals("Nubank", json.at("/contas/0/nome").asText());
      assertEquals("BRL", json.at("/contas/0/moeda").asText());
      assertTrue(json.at("/contas/0/ativo").asBoolean());
    }
  }

  @Test
  void filtroAtivoSeparaContasInativas() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var ativa = criarConta(sessao, "Carteira", BigDecimal.ZERO, "2026-01-01");
    var inativa = criarConta(sessao, "Poupanca antiga", BigDecimal.ZERO, "2026-01-01");
    desativarConta(sessao, inativa, "Poupanca antiga");

    try (var cliente = conectar(token.segredo())) {
      var inativas = json(chamar(cliente, "listar_contas", corpo("ativo", false)));
      assertEquals(1, inativas.get("contas").size());
      assertEquals(inativa.toString(), inativas.at("/contas/0/id").asText());
      assertFalse(inativas.at("/contas/0/ativo").asBoolean());

      var ativas = json(chamar(cliente, "listar_contas", corpo("ativo", true)));
      assertEquals(1, ativas.get("contas").size());
      assertEquals(ativa.toString(), ativas.at("/contas/0/id").asText());
    }
  }

  @Test
  void usuarioSemContasRecebeListaVazia() {
    var token = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      var resposta = chamar(cliente, "listar_contas", Map.of());

      assertFalse(resposta.isError());
      assertEquals(0, json(resposta).get("contas").size());
    }
  }

  private static void desativarConta(String sessao, UUID contaId, String nome) {
    given()
        .auth()
        .oauth2(sessao)
        .contentType("application/json")
        .body(
            corpo(
                "nome",
                nome,
                "moeda",
                "BRL",
                "saldoInicial",
                BigDecimal.ZERO,
                "dataSaldoInicial",
                "2026-01-01",
                "ativo",
                false))
        .when()
        .put("/api/contas/{id}", contaId)
        .then()
        .statusCode(200);
  }

  private static String email() {
    return "conta-mcp-" + UUID.randomUUID() + "@example.com";
  }
}
