package com.joaovpg.economize.transacao.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.assertValor;
import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.corpo;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarConta;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarTransacao;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarTransferencia;
import static com.joaovpg.economize.shared.mcp.McpTestes.encontrar;
import static com.joaovpg.economize.shared.mcp.McpTestes.json;
import static com.joaovpg.economize.shared.mcp.McpTestes.lancar;
import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.joaovpg.economize.shared.mcp.McpTestes;
import io.quarkus.test.junit.QuarkusTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Conta Abertura (saldo inicial 1000 em 01/03/2026): despesa efetivada 100 em 05/03; receita
 * planejada 200 em 20/03; transferencia de 150 para a Poupanca em 15/03; aluguel planejado de 300
 * todo dia 25 (ocorrencias virtuais); despesa planejada 50 em 10/04. Conta Futura (saldo 500, a
 * partir de 01/05/2026) so tem saldo depois dessa data.
 *
 * <p>Abertura: 31/03 = 1000 - 100 + 200 - 150 - 300 = 650; 30/04 = 650 - 300 - 50 = 300; 31/05 =
 * 300 - 300 = 0. Poupanca: 31/03 = 150. Futura: 31/05 = 500.
 */
@QuarkusTest
class TransacaoFerramentasSaldosTest {
  private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

  @Test
  void saldoDeCadaContaAoFimDaDataEIncluiPlanejadosTransferenciasEOcorrenciasVirtuais() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var em10DeMarco = json(chamar(cliente, "consultar_saldos", corpo("data", "2026-03-10")));
      assertEquals("2026-03-10", em10DeMarco.get("data").asText());
      assertValor("900.00", saldo(em10DeMarco, cenario.abertura()));
      assertValor("0", saldo(em10DeMarco, cenario.poupanca()));
      assertValor("0", saldo(em10DeMarco, cenario.futura()));
      assertValor("900.00", em10DeMarco.get("total"));
      assertEquals(3, em10DeMarco.get("contas").size());

      var fimDeMarco = json(chamar(cliente, "consultar_saldos", corpo("data", "2026-03-31")));
      assertValor("650.00", saldo(fimDeMarco, cenario.abertura()));
      assertValor("150.00", saldo(fimDeMarco, cenario.poupanca()));
      assertValor("800.00", fimDeMarco.get("total"));

      var fimDeAbril = json(chamar(cliente, "consultar_saldos", corpo("data", "2026-04-30")));
      assertValor("300.00", saldo(fimDeAbril, cenario.abertura()));
      assertValor("150.00", saldo(fimDeAbril, cenario.poupanca()));
      assertValor("450.00", fimDeAbril.get("total"));

      var fimDeMaio = json(chamar(cliente, "consultar_saldos", corpo("data", "2026-05-31")));
      // O aluguel de maio (dia 25) tambem entra: a Abertura chega a zero.
      assertValor("0", saldo(fimDeMaio, cenario.abertura()));
      assertValor("500.00", saldo(fimDeMaio, cenario.futura()));
      assertValor("650.00", fimDeMaio.get("total"));
    }
  }

  @Test
  void fimDeMesTemOMesmoSaldoDaAberturaDoMesSeguintePeloHttp() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var fimDeMarco = json(chamar(cliente, "consultar_saldos", corpo("data", "2026-03-31")));

      for (var conta : List.of(cenario.abertura(), cenario.poupanca())) {
        var abertura = aberturaHttp(cenario.sessao(), "2026-04", conta);
        assertValor(abertura.toPlainString(), saldo(fimDeMarco, conta));
      }
      assertValor("650.00", saldo(fimDeMarco, cenario.abertura()));
    }
  }

  @Test
  void semDataUsaHojeNoFusoDoUsuario() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var antes = LocalDate.now(FUSO);
      var resposta = json(chamar(cliente, "consultar_saldos", Map.of()));
      var depois = LocalDate.now(FUSO);

      var data = LocalDate.parse(resposta.get("data").asText());
      assertTrue(!data.isBefore(antes) && !data.isAfter(depois), "data: " + data);
    }
  }

  @Test
  void dataInvalidaOuAcimaDeDozeMesesEhRecusada() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var malformada = chamar(cliente, "consultar_saldos", corpo("data", "2026-02-30"));
      assertTrue(malformada.isError());
      assertTrue(McpTestes.texto(malformada).startsWith("data"));

      var acimaDoLimite =
          chamar(
              cliente,
              "consultar_saldos",
              corpo("data", LocalDate.now(FUSO).plusMonths(13).toString()));
      assertTrue(acimaDoLimite.isError());
      assertTrue(McpTestes.texto(acimaDoLimite).contains("12 meses"));

      var dentroDoLimite =
          chamar(
              cliente,
              "consultar_saldos",
              corpo("data", LocalDate.now(FUSO).plusMonths(11).toString()));
      assertFalse(dentroDoLimite.isError());
    }
  }

  @Test
  void naoListaContasDeOutroUsuario() {
    var cenario = cenario();
    var sessaoOutro = cadastrarUsuario(email(), "America/Sao_Paulo");
    var contaAlheia = criarConta(sessaoOutro, "Alheia", new BigDecimal("777.00"), "2026-03-01");

    try (var cliente = conectar(cenario.token().segredo())) {
      var resposta = json(chamar(cliente, "consultar_saldos", corpo("data", "2026-03-31")));

      assertEquals(3, resposta.get("contas").size());
      assertFalse(
          resposta.get("contas").toString().contains(contaAlheia.toString()),
          () -> "conta alheia apareceu: " + resposta);
      assertValor("800.00", resposta.get("total"));
    }
  }

  private static BigDecimal aberturaHttp(String sessao, String mes, UUID contaId) {
    var texto =
        given()
            .auth()
            .oauth2(sessao)
            .queryParam("inicio", mes)
            .queryParam("fim", mes)
            .when()
            .get("/api/transacoes")
            .then()
            .statusCode(200)
            .extract()
            .jsonPath()
            .getString(
                "saldosAberturaPorConta.find { it.contaId == '%s' }.saldoAbertura"
                    .formatted(contaId));
    return new BigDecimal(texto);
  }

  private static JsonNode saldo(JsonNode resposta, UUID contaId) {
    return encontrar(
            resposta.get("contas"), conta -> contaId.toString().equals(conta.get("id").asText()))
        .get("saldo");
  }

  private static Cenario cenario() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var abertura = criarConta(sessao, "Abertura", new BigDecimal("1000.00"), "2026-03-01");
    var poupanca = criarConta(sessao, "Poupanca", BigDecimal.ZERO, "2026-03-01");
    var futura = criarConta(sessao, "Futura", new BigDecimal("500.00"), "2026-05-01");
    lancar(
        sessao,
        abertura,
        null,
        "DESPESA",
        "EFETIVADA",
        "Mercado",
        new BigDecimal("100.00"),
        "2026-03-05");
    lancar(
        sessao,
        abertura,
        null,
        "RECEITA",
        "PLANEJADA",
        "Freela",
        new BigDecimal("200.00"),
        "2026-03-20");
    lancar(
        sessao,
        abertura,
        null,
        "DESPESA",
        "PLANEJADA",
        "Conserto",
        new BigDecimal("50.00"),
        "2026-04-10");
    criarTransferencia(
        sessao, abertura, poupanca, "EFETIVADA", new BigDecimal("150.00"), "2026-03-15");
    criarTransacao(
        sessao,
        corpo(
            "contaId",
            abertura.toString(),
            "categoriaId",
            null,
            "situacao",
            "PLANEJADA",
            "tipo",
            "DESPESA",
            "descricao",
            "Aluguel",
            "observacoes",
            null,
            "valor",
            new BigDecimal("300.00"),
            "dataFinanceira",
            "2026-03-25",
            "repeticao",
            Map.of(
                "frequencia",
                "MENSAL",
                "intervalo",
                1,
                "ancoragem",
                "DIA_DO_MES",
                "termino",
                Map.of("tipo", "INDEFINIDO"))));
    return new Cenario(sessao, token, abertura, poupanca, futura);
  }

  private static String email() {
    return "saldos-mcp-" + UUID.randomUUID() + "@example.com";
  }

  private record Cenario(
      String sessao, McpTestes.Token token, UUID abertura, UUID poupanca, UUID futura) {}
}
