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
import static com.joaovpg.economize.shared.mcp.McpTestes.texto;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTest;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class TransacaoFerramentasExtratoTest {
  private static final int TOTAL_ITENS_PAGINADOS = 101;

  @Test
  void extratoTrazValorAssinadoParcelaContaECategoriaSemObservacoes() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var contaC = criarConta(sessao, "Conta C", BigDecimal.ZERO, "2026-05-01");
    var contaD = criarConta(sessao, "Conta D", BigDecimal.ZERO, "2026-05-01");
    var casa = criarCategoria(sessao, "Casa", null);
    criarTransacao(
        sessao,
        corpo(
            "contaId", contaC.toString(),
            "categoriaId", casa.toString(),
            "situacao", "EFETIVADA",
            "tipo", "DESPESA",
            "descricao", "Luz",
            "observacoes", "dado-interno-xyz",
            "valor", new BigDecimal("120.50"),
            "dataFinanceira", "2026-05-10",
            "repeticao", null));
    lancar(
        sessao,
        contaC,
        null,
        "RECEITA",
        "EFETIVADA",
        "Salario",
        new BigDecimal("1000.00"),
        "2026-05-05");
    criarTransacao(
        sessao,
        corpo(
            "contaId",
            contaC.toString(),
            "categoriaId",
            casa.toString(),
            "situacao",
            "PLANEJADA",
            "tipo",
            "DESPESA",
            "descricao",
            "Notebook",
            "observacoes",
            null,
            "valor",
            new BigDecimal("80.00"),
            "dataFinanceira",
            "2026-05-15",
            "repeticao",
            Map.of(
                "frequencia",
                "MENSAL",
                "intervalo",
                1,
                "ancoragem",
                "DIA_DO_MES",
                "termino",
                Map.of(
                    "tipo", "PARCELAS",
                    "numeroPrimeiraParcela", 2,
                    "totalParcelas", 3))));
    criarTransferencia(sessao, contaC, contaD, "EFETIVADA", new BigDecimal("300.00"), "2026-05-20");

    try (var cliente = conectar(token.segredo())) {
      var resposta =
          chamar(
              cliente,
              "consultar_transacoes",
              corpo(
                  "inicio", "2026-05", "fim", "2026-05", "categoriaIds", List.of(casa.toString())));
      var extrato = json(resposta);
      assertEquals("2026-05", extrato.at("/periodo/inicio").asText());
      assertEquals(1, extrato.get("pagina").asInt());
      assertEquals(2, extrato.get("itens").size());

      var luz =
          encontrar(extrato.get("itens"), item -> "Luz".equals(item.get("descricao").asText()));
      assertValor("-120.50", luz.get("valor"));
      assertEquals("DESPESA", luz.get("tipo").asText());
      assertEquals("EFETIVADA", luz.get("situacao").asText());
      assertEquals("2026-05-10", luz.get("data").asText());
      assertEquals("Conta C", luz.at("/conta/nome").asText());
      assertEquals("Casa", luz.at("/categoria/nome").asText());
      assertFalse(luz.hasNonNull("numeroParcela"));

      var notebook =
          encontrar(
              extrato.get("itens"), item -> "Notebook".equals(item.get("descricao").asText()));
      assertValor("-80.00", notebook.get("valor"));
      assertEquals("PLANEJADA", notebook.get("situacao").asText());
      assertEquals(2, notebook.get("numeroParcela").asInt());
      assertEquals(3, notebook.get("totalParcelas").asInt());

      var textoResposta = texto(resposta);
      assertFalse(textoResposta.contains("dado-interno-xyz"));
      assertFalse(textoResposta.contains("observacoes"));
    }
  }

  @Test
  void transferenciasEntramSomenteQuandoSolicitadasComFlag() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var contaC = criarConta(sessao, "Conta C", BigDecimal.ZERO, "2026-05-01");
    var contaD = criarConta(sessao, "Conta D", BigDecimal.ZERO, "2026-05-01");
    lancar(
        sessao,
        contaC,
        null,
        "DESPESA",
        "EFETIVADA",
        "Cafe",
        new BigDecimal("10.00"),
        "2026-05-03");
    criarTransferencia(sessao, contaC, contaD, "EFETIVADA", new BigDecimal("300.00"), "2026-05-20");

    try (var cliente = conectar(token.segredo())) {
      // A transferencia aparece nos dois lados: saida na origem e entrada no destino.
      var semFlag =
          json(
              chamar(
                  cliente, "consultar_transacoes", corpo("inicio", "2026-05", "fim", "2026-05")));
      assertEquals(3, semFlag.get("totalItens").asInt());

      var somenteTransferencias =
          json(
              chamar(
                  cliente,
                  "consultar_transacoes",
                  corpo("inicio", "2026-05", "fim", "2026-05", "transferencias", true)));
      assertEquals(2, somenteTransferencias.get("totalItens").asInt());
      assertEquals("Transferencia", somenteTransferencias.at("/itens/0/descricao").asText());
      assertEquals("Transferencia", somenteTransferencias.at("/itens/1/descricao").asText());
      assertEquals("TRANSFERENCIA", somenteTransferencias.at("/itens/0/origem").asText());
      assertFalse(somenteTransferencias.at("/itens/0").has("tipo"));
    }
  }

  @Test
  void paginaDe100ItensEhSeguidaPorUmaUltimaPaginaEDepoisVazia() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var conta = criarConta(sessao, "Carteira", BigDecimal.ZERO, "2026-06-01");
    for (var i = 1; i <= TOTAL_ITENS_PAGINADOS; i++) {
      lancar(
          sessao, conta, null, "DESPESA", "EFETIVADA", "Item " + i, BigDecimal.ONE, "2026-06-01");
    }

    try (var cliente = conectar(token.segredo())) {
      var primeira =
          json(
              chamar(
                  cliente, "consultar_transacoes", corpo("inicio", "2026-06", "fim", "2026-06")));
      assertEquals(100, primeira.get("itens").size());
      assertEquals(TOTAL_ITENS_PAGINADOS, primeira.get("totalItens").asInt());
      assertTrue(primeira.get("temProximaPagina").asBoolean());

      var segunda =
          json(
              chamar(
                  cliente,
                  "consultar_transacoes",
                  corpo("inicio", "2026-06", "fim", "2026-06", "pagina", 2)));
      assertEquals(1, segunda.get("itens").size());
      assertEquals(2, segunda.get("pagina").asInt());
      assertFalse(segunda.get("temProximaPagina").asBoolean());

      var alemDoFim =
          json(
              chamar(
                  cliente,
                  "consultar_transacoes",
                  corpo("inicio", "2026-06", "fim", "2026-06", "pagina", 3)));
      assertEquals(0, alemDoFim.get("itens").size());
      assertEquals(TOTAL_ITENS_PAGINADOS, alemDoFim.get("totalItens").asInt());
      assertFalse(alemDoFim.get("temProximaPagina").asBoolean());

      var paginaZero =
          chamar(
              cliente,
              "consultar_transacoes",
              corpo("inicio", "2026-06", "fim", "2026-06", "pagina", 0));
      assertTrue(paginaZero.isError());
      assertTrue(texto(paginaZero).startsWith("pagina"));
    }
  }

  @Test
  void periodoDefaultEhOMesAtualNoFusoDoUsuario() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);

    try (var cliente = conectar(token.segredo())) {
      var antes = YearMonth.now(ZoneId.of("America/Sao_Paulo"));
      var extrato = json(chamar(cliente, "consultar_transacoes", Map.of()));
      var depois = YearMonth.now(ZoneId.of("America/Sao_Paulo"));

      var mes = extrato.at("/periodo/inicio").asText();
      assertTrue(mes.equals(antes.toString()) || mes.equals(depois.toString()), mes);
      assertEquals(mes, extrato.at("/periodo/fim").asText());
    }
  }

  @Test
  void entradasInvalidasSaoRecusadasComMensagemClara() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var outro = cadastrarUsuario(email(), "America/Sao_Paulo");
    var contaAlheia = criarConta(outro, "Alheia", BigDecimal.ZERO, "2026-05-01");

    try (var cliente = conectar(token.segredo())) {
      var soInicio = chamar(cliente, "consultar_transacoes", corpo("inicio", "2026-05"));
      assertTrue(soInicio.isError());
      assertTrue(texto(soInicio).startsWith("periodo"));

      var invertido =
          chamar(cliente, "consultar_transacoes", corpo("inicio", "2026-06", "fim", "2026-05"));
      assertTrue(invertido.isError());

      var longo =
          chamar(cliente, "consultar_transacoes", corpo("inicio", "2026-01", "fim", "2027-02"));
      assertTrue(longo.isError());

      var mesInvalido =
          chamar(cliente, "consultar_transacoes", corpo("inicio", "2026-13", "fim", "2026-13"));
      assertTrue(mesInvalido.isError());
      assertTrue(texto(mesInvalido).contains("AAAA-MM"));

      var uuidInvalido =
          chamar(cliente, "consultar_transacoes", corpo("contaIds", List.of("nao-e-uuid")));
      assertTrue(uuidInvalido.isError());
      assertFalse(texto(uuidInvalido).contains("nao-e-uuid"));

      var contaDeOutro =
          chamar(
              cliente,
              "consultar_transacoes",
              corpo(
                  "inicio",
                  "2026-05",
                  "fim",
                  "2026-05",
                  "contaIds",
                  List.of(contaAlheia.toString())));
      assertTrue(contaDeOutro.isError());
      assertTrue(texto(contaDeOutro).contains("Recurso nao encontrado"));
    }
  }

  @Test
  void extratoNaoMostraItensDeOutroUsuario() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var conta = criarConta(sessao, "Minha", BigDecimal.ZERO, "2026-05-01");
    lancar(
        sessao,
        conta,
        null,
        "DESPESA",
        "EFETIVADA",
        "Meu gasto",
        new BigDecimal("10.00"),
        "2026-05-03");
    var sessaoOutro = cadastrarUsuario(email(), "America/Sao_Paulo");
    var contaOutro = criarConta(sessaoOutro, "Dele", BigDecimal.ZERO, "2026-05-01");
    lancar(
        sessaoOutro,
        contaOutro,
        null,
        "DESPESA",
        "EFETIVADA",
        "Gasto alheio",
        new BigDecimal("999.00"),
        "2026-05-03");

    try (var cliente = conectar(token.segredo())) {
      var resposta =
          chamar(cliente, "consultar_transacoes", corpo("inicio", "2026-05", "fim", "2026-05"));
      var extrato = json(resposta);

      assertEquals(1, extrato.get("totalItens").asInt());
      assertEquals("Meu gasto", extrato.at("/itens/0/descricao").asText());
      assertFalse(texto(resposta).contains("Gasto alheio"));
    }
  }

  private static String email() {
    return "extrato-mcp-" + UUID.randomUUID() + "@example.com";
  }
}
