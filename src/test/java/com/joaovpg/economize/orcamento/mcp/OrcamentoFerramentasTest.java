package com.joaovpg.economize.orcamento.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.assertValor;
import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.corpo;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarCategoria;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarConta;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarOrcamento;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.json;
import static com.joaovpg.economize.shared.mcp.McpTestes.lancar;
import static com.joaovpg.economize.shared.mcp.McpTestes.texto;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.joaovpg.economize.shared.mcp.McpTestes;
import io.quarkus.test.junit.QuarkusTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Orcamento "Mercado mensal" (limite 500, mensal desde 03/2026, categoria Mercado). Marco: despesa
 * efetivada 120 e planejada 80 em Mercado; receita de 999 em Mercado (nao conta); despesa de 50 sem
 * categoria (nao conta). Abril: despesa efetivada de 600 em Mercado.
 */
@QuarkusTest
class OrcamentoFerramentasTest {

  @Test
  void listarOrcamentosTrazConsumoDoMesEReferencia() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var resposta = json(chamar(cliente, "listar_orcamentos", corpo("mes", "2026-03")));
      assertEquals(1, resposta.get("orcamentos").size());

      var orcamento = resposta.at("/orcamentos/0");
      assertEquals(cenario.orcamento().toString(), orcamento.get("id").asText());
      assertEquals("Mercado mensal", orcamento.get("nome").asText());
      assertValor("500.00", orcamento.get("limite"));
      assertEquals(1, orcamento.get("mesesPorPeriodo").asInt());
      assertEquals("2026-03", orcamento.get("mesInicial").asText());
      assertEquals("Mercado", orcamento.at("/categorias/0/nome").asText());

      var periodo = orcamento.get("periodoReferencia");
      assertEquals("2026-03", periodo.get("mesInicial").asText());
      assertEquals("2026-03", periodo.get("mesFinal").asText());
      assertValor("500.00", periodo.get("limite"));
      assertValor("120.00", periodo.get("realizado"));
      assertValor("80.00", periodo.get("planejado"));
      assertValor("200.00", periodo.get("consumido"));
      assertValor("300.00", periodo.get("disponivel"));
      assertFalse(periodo.get("excedido").asBoolean());
    }
  }

  @Test
  void periodosDoOrcamentoSaoListadosDoMaisAntigoAoMaisRecenteEMarcamExcesso() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var resposta =
          json(
              chamar(
                  cliente,
                  "consultar_periodos_orcamento",
                  corpo(
                      "orcamentoId",
                      cenario.orcamento().toString(),
                      "ate",
                      "2026-04",
                      "quantidade",
                      2)));

      assertEquals(2, resposta.get("periodos").size());
      var marco = resposta.at("/periodos/0");
      assertEquals("2026-03", marco.get("mesInicial").asText());
      assertValor("200.00", marco.get("consumido"));
      assertFalse(marco.get("excedido").asBoolean());

      var abril = resposta.at("/periodos/1");
      assertEquals("2026-04", abril.get("mesInicial").asText());
      assertValor("600.00", abril.get("realizado"));
      assertValor("600.00", abril.get("consumido"));
      assertValor("-100.00", abril.get("disponivel"));
      assertTrue(abril.get("excedido").asBoolean());
    }
  }

  @Test
  void orcamentoDeOutroUsuarioOuIdInvalidoEhRecusado() {
    var cenario = cenario();
    var sessaoOutro = cadastrarUsuario(email(), "America/Sao_Paulo");
    var categoriaAlheia = criarCategoria(sessaoOutro, "Alheia", null);
    var orcamentoAlheio =
        criarOrcamento(sessaoOutro, "Alheio", new BigDecimal("100.00"), "2026-03", categoriaAlheia);

    try (var cliente = conectar(cenario.token().segredo())) {
      var alheio =
          chamar(
              cliente,
              "consultar_periodos_orcamento",
              corpo("orcamentoId", orcamentoAlheio.toString(), "ate", "2026-04"));
      assertTrue(alheio.isError());
      var inexistente =
          chamar(
              cliente,
              "consultar_periodos_orcamento",
              corpo("orcamentoId", UUID.randomUUID().toString(), "ate", "2026-04"));
      assertEquals(texto(inexistente), texto(alheio));
      assertTrue(texto(alheio).contains("Orcamento nao encontrado"));

      var idInvalido = chamar(cliente, "consultar_periodos_orcamento", corpo("orcamentoId", "abc"));
      assertTrue(idInvalido.isError());
      assertTrue(texto(idInvalido).startsWith("orcamentoId"));
      assertFalse(texto(idInvalido).contains("abc"));

      var quantidadeAcima =
          chamar(
              cliente,
              "consultar_periodos_orcamento",
              corpo("orcamentoId", cenario.orcamento().toString(), "quantidade", 13));
      assertTrue(quantidadeAcima.isError());
    }
  }

  @Test
  void listaVaziaQuandoOUsuarioNaoTemOrcamentos() {
    var token = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      var resposta = json(chamar(cliente, "listar_orcamentos", corpo("mes", "2026-03")));
      assertEquals(0, resposta.get("orcamentos").size());
    }
  }

  @Test
  void listarOrcamentosNaoMostraOrcamentoDeOutroUsuario() {
    var cenario = cenario();
    var sessaoOutro = cadastrarUsuario(email(), "America/Sao_Paulo");
    var categoriaAlheia = criarCategoria(sessaoOutro, "Alheia", null);
    criarOrcamento(
        sessaoOutro, "Orcamento alheio", new BigDecimal("100.00"), "2026-03", categoriaAlheia);

    try (var cliente = conectar(cenario.token().segredo())) {
      var resposta = json(chamar(cliente, "listar_orcamentos", corpo("mes", "2026-03")));

      assertEquals(1, resposta.get("orcamentos").size());
      assertEquals("Mercado mensal", resposta.at("/orcamentos/0/nome").asText());
    }
  }

  private static Cenario cenario() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var conta = criarConta(sessao, "Conta", BigDecimal.ZERO, "2026-03-01");
    var mercado = criarCategoria(sessao, "Mercado", null);
    var orcamento =
        criarOrcamento(sessao, "Mercado mensal", new BigDecimal("500.00"), "2026-03", mercado);
    lancar(
        sessao,
        conta,
        mercado,
        "DESPESA",
        "EFETIVADA",
        "Feira",
        new BigDecimal("120.00"),
        "2026-03-05");
    lancar(
        sessao,
        conta,
        mercado,
        "DESPESA",
        "PLANEJADA",
        "Feira grande",
        new BigDecimal("80.00"),
        "2026-03-20");
    lancar(
        sessao,
        conta,
        mercado,
        "RECEITA",
        "EFETIVADA",
        "Reembolso",
        new BigDecimal("999.00"),
        "2026-03-21");
    lancar(
        sessao,
        conta,
        null,
        "DESPESA",
        "EFETIVADA",
        "Sem categoria",
        new BigDecimal("50.00"),
        "2026-03-22");
    lancar(
        sessao,
        conta,
        mercado,
        "DESPESA",
        "EFETIVADA",
        "Feira de abril",
        new BigDecimal("600.00"),
        "2026-04-10");
    return new Cenario(token, orcamento);
  }

  private static String email() {
    return "orcamento-mcp-" + UUID.randomUUID() + "@example.com";
  }

  private record Cenario(McpTestes.Token token, UUID orcamento) {}
}
