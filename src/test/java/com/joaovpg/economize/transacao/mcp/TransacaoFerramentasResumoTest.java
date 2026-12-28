package com.joaovpg.economize.transacao.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.assertValor;
import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.corpo;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarCategoria;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarConta;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarTransacao;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarTransferencia;
import static com.joaovpg.economize.shared.mcp.McpTestes.encontrar;
import static com.joaovpg.economize.shared.mcp.McpTestes.json;
import static com.joaovpg.economize.shared.mcp.McpTestes.lancar;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.joaovpg.economize.shared.mcp.McpTestes;
import io.quarkus.test.junit.QuarkusTest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Valores calculados a mao. Conta Corrente (saldo inicial 1000 em 03/2026) e Poupanca.
 *
 * <p>Marco: Feira 100 efetivada (Mercado, sub de Alimentacao); Restaurante 50 planejada
 * (Alimentacao); Salario 2000 efetivada (sem categoria); Padaria 30 efetivada (sem categoria);
 * Aluguel 300 mensal planejado dia 25 (Transporte); transferencia 400 para a Poupanca (fora).
 *
 * <p>Abril: Onibus 200 efetivada (Transporte); Freela 500 planejada (sem categoria); Aluguel 300
 * planejado dia 25 (Transporte).
 */
@QuarkusTest
class TransacaoFerramentasResumoTest {

  @Test
  void resumoTrazTotaisPorMesECategoriaSeparandoRealizadoEPlanejado() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var resumo =
          json(chamar(cliente, "resumir_transacoes", corpo("inicio", "2026-03", "fim", "2026-04")));

      assertEquals("2026-03", resumo.at("/periodo/inicio").asText());
      assertEquals("2026-04", resumo.at("/periodo/fim").asText());
      valoresEsperados(resumo.at("/totais/receitas"), "2000.00", "500.00");
      valoresEsperados(resumo.at("/totais/despesas"), "330.00", "650.00");
      valoresEsperados(resumo.at("/totais/resultado"), "1670.00", "-150.00");

      assertEquals(2, resumo.get("porMes").size());
      var marco = encontrar(resumo.get("porMes"), mes -> "2026-03".equals(mes.get("mes").asText()));
      valoresEsperados(marco.at("/totais/receitas"), "2000.00", "0.00");
      valoresEsperados(marco.at("/totais/despesas"), "130.00", "350.00");
      valoresEsperados(marco.at("/totais/resultado"), "1870.00", "-350.00");
      var abril = encontrar(resumo.get("porMes"), mes -> "2026-04".equals(mes.get("mes").asText()));
      valoresEsperados(abril.at("/totais/receitas"), "0.00", "500.00");
      valoresEsperados(abril.at("/totais/despesas"), "200.00", "300.00");
      valoresEsperados(abril.at("/totais/resultado"), "-200.00", "200.00");

      assertEquals(4, resumo.get("porCategoria").size());
      assertEquals("Transporte", resumo.at("/porCategoria/0/categoria/nome").asText());
      var transporte = categoria(resumo, "Transporte");
      valoresEsperados(transporte.at("/despesas"), "200.00", "600.00");
      assertEquals(2, transporte.get("meses").size());
      assertFalse(transporte.has("receitas"));
      var mercado = categoria(resumo, "Mercado");
      valoresEsperados(mercado.at("/despesas"), "100.00", "0.00");
      assertEquals("Alimentacao", mercado.at("/categoria/categoriaPaiNome").asText());
      assertEquals(
          cenario.alimentacao().toString(), mercado.at("/categoria/categoriaPaiId").asText());
      valoresEsperados(grupo(resumo, "2026-03", "Alimentacao").at("/despesas"), "0.00", "50.00");
      valoresEsperados(
          grupo(resumo, "2026-03", "Sem categoria").at("/receitas"), "2000.00", "0.00");
      valoresEsperados(grupo(resumo, "2026-03", "Sem categoria").at("/despesas"), "30.00", "0.00");
      valoresEsperados(grupo(resumo, "2026-03", "Transporte").at("/despesas"), "0.00", "300.00");
      valoresEsperados(grupo(resumo, "2026-04", "Transporte").at("/despesas"), "200.00", "300.00");
      valoresEsperados(grupo(resumo, "2026-04", "Sem categoria").at("/receitas"), "0.00", "500.00");
    }
  }

  @Test
  void filtroDeCategoriaIncluiSubcategorias() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var resumo =
          json(
              chamar(
                  cliente,
                  "resumir_transacoes",
                  corpo(
                      "inicio", "2026-03",
                      "fim", "2026-04",
                      "categoriaIds", List.of(cenario.alimentacao().toString()))));

      valoresEsperados(resumo.at("/totais/despesas"), "100.00", "50.00");
      valoresEsperados(resumo.at("/totais/receitas"), "0.00", "0.00");
      assertEquals(2, resumo.get("porCategoria").size());
      assertEquals(1, resumo.get("porMes").size());
    }
  }

  @Test
  void semCategoriaSomaItensSemCategoriaAosFiltrosDeCategoria() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var resumo =
          json(
              chamar(
                  cliente,
                  "resumir_transacoes",
                  corpo(
                      "inicio",
                      "2026-03",
                      "fim",
                      "2026-04",
                      "categoriaIds",
                      List.of(cenario.alimentacao().toString()),
                      "semCategoria",
                      true)));

      valoresEsperados(resumo.at("/totais/receitas"), "2000.00", "500.00");
      valoresEsperados(resumo.at("/totais/despesas"), "130.00", "50.00");
      valoresEsperados(resumo.at("/totais/resultado"), "1870.00", "450.00");
    }
  }

  @Test
  void filtroDeContaSemMovimentoRetornaTotaisZerados() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var resumo =
          json(
              chamar(
                  cliente,
                  "resumir_transacoes",
                  corpo(
                      "inicio", "2026-03",
                      "fim", "2026-04",
                      "contaIds", List.of(cenario.poupanca().toString()))));

      valoresEsperados(resumo.at("/totais/receitas"), "0.00", "0.00");
      valoresEsperados(resumo.at("/totais/despesas"), "0.00", "0.00");
      assertEquals(0, resumo.get("porMes").size());
      assertEquals(0, resumo.get("porCategoria").size());
    }
  }

  @Test
  void resumoAnualComVinteCategoriasCabeNoLimiteDeRespostaDosAgentes() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var conta = criarConta(sessao, "Conta", BigDecimal.ZERO, "2025-01-01");
    for (var i = 0; i < 20; i++) {
      var categoria = criarCategoria(sessao, "Categoria de gastos " + i, null);
      criarTransacao(
          sessao,
          corpo(
              "contaId",
              conta.toString(),
              "categoriaId",
              categoria.toString(),
              "situacao",
              "PLANEJADA",
              "tipo",
              "DESPESA",
              "descricao",
              "Gasto",
              "observacoes",
              null,
              "valor",
              new BigDecimal("1234.56"),
              "dataFinanceira",
              "2025-01-10",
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
    }

    try (var cliente = conectar(token.segredo())) {
      var resposta =
          chamar(cliente, "resumir_transacoes", corpo("inicio", "2025-01", "fim", "2025-12"));
      assertEquals(20, json(resposta).get("porCategoria").size());
      var tamanho = McpTestes.texto(resposta).length();
      assertTrue(tamanho < 50_000, "resposta com " + tamanho + " caracteres");
    }
  }

  @Test
  void periodoInvalidoEhRecusadoComoErroDaFerramenta() {
    var cenario = cenario();

    try (var cliente = conectar(cenario.token().segredo())) {
      var fimAnterior =
          chamar(cliente, "resumir_transacoes", corpo("inicio", "2026-04", "fim", "2026-03"));
      assertTrue(fimAnterior.isError());

      var acimaDeDoze =
          chamar(cliente, "resumir_transacoes", corpo("inicio", "2026-01", "fim", "2027-01"));
      assertTrue(acimaDeDoze.isError());

      var soUmLimite = chamar(cliente, "resumir_transacoes", corpo("inicio", "2026-03"));
      assertTrue(soUmLimite.isError());

      var mesMalformado =
          chamar(cliente, "resumir_transacoes", corpo("inicio", "2026-3", "fim", "2026-04"));
      assertTrue(mesMalformado.isError());
    }
  }

  @Test
  void contaDeOutroUsuarioNaoEhVistaPeloResumo() {
    var cenario = cenario();
    var sessaoOutro = cadastrarUsuario(email(), "America/Sao_Paulo");
    var contaAlheia = criarConta(sessaoOutro, "Alheia", BigDecimal.ZERO, "2026-03-01");
    lancar(
        sessaoOutro,
        contaAlheia,
        null,
        "DESPESA",
        "EFETIVADA",
        "Gasto alheio",
        new BigDecimal("999.00"),
        "2026-03-05");

    try (var cliente = conectar(cenario.token().segredo())) {
      var resposta =
          chamar(
              cliente,
              "resumir_transacoes",
              corpo(
                  "inicio", "2026-03",
                  "fim", "2026-03",
                  "contaIds", List.of(contaAlheia.toString())));

      assertTrue(resposta.isError());
      assertTrue(McpTestes.texto(resposta).contains("Recurso nao encontrado"));
    }
  }

  private static void valoresEsperados(JsonNode valores, String realizado, String planejado) {
    assertValor(realizado, valores.get("realizado"));
    assertValor(planejado, valores.get("planejado"));
  }

  private static JsonNode categoria(JsonNode resumo, String nome) {
    return encontrar(
        resumo.get("porCategoria"), grupo -> nome.equals(grupo.at("/categoria/nome").asText()));
  }

  private static JsonNode grupo(JsonNode resumo, String mes, String categoria) {
    return encontrar(
        categoria(resumo, categoria).get("meses"), item -> mes.equals(item.get("mes").asText()));
  }

  private static Cenario cenario() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var contaCorrente =
        criarConta(sessao, "Conta Corrente", new BigDecimal("1000.00"), "2026-03-01");
    var poupanca = criarConta(sessao, "Poupanca", BigDecimal.ZERO, "2026-03-01");
    var alimentacao = criarCategoria(sessao, "Alimentacao", null);
    var mercado = criarCategoria(sessao, "Mercado", alimentacao);
    var transporte = criarCategoria(sessao, "Transporte", null);

    lancar(
        sessao,
        contaCorrente,
        mercado,
        "DESPESA",
        "EFETIVADA",
        "Feira",
        new BigDecimal("100.00"),
        "2026-03-05");
    lancar(
        sessao,
        contaCorrente,
        alimentacao,
        "DESPESA",
        "PLANEJADA",
        "Restaurante",
        new BigDecimal("50.00"),
        "2026-03-10");
    lancar(
        sessao,
        contaCorrente,
        null,
        "RECEITA",
        "EFETIVADA",
        "Salario",
        new BigDecimal("2000.00"),
        "2026-03-15");
    lancar(
        sessao,
        contaCorrente,
        null,
        "DESPESA",
        "EFETIVADA",
        "Padaria",
        new BigDecimal("30.00"),
        "2026-03-20");
    lancar(
        sessao,
        contaCorrente,
        transporte,
        "DESPESA",
        "EFETIVADA",
        "Onibus",
        new BigDecimal("200.00"),
        "2026-04-02");
    lancar(
        sessao,
        contaCorrente,
        null,
        "RECEITA",
        "PLANEJADA",
        "Freela",
        new BigDecimal("500.00"),
        "2026-04-03");
    criarTransacao(
        sessao,
        corpo(
            "contaId",
            contaCorrente.toString(),
            "categoriaId",
            transporte.toString(),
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
    criarTransferencia(
        sessao, contaCorrente, poupanca, "EFETIVADA", new BigDecimal("400.00"), "2026-03-12");

    return new Cenario(token, alimentacao, poupanca);
  }

  private static String email() {
    return "resumo-mcp-" + UUID.randomUUID() + "@example.com";
  }

  private record Cenario(McpTestes.Token token, UUID alimentacao, UUID poupanca) {}
}
