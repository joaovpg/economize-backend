package com.joaovpg.economize.shared.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectarSemEstado;
import static com.joaovpg.economize.shared.mcp.McpTestes.corpo;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarConta;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

@QuarkusTest
class McpSegurancaTest {
  @Inject AgroalDataSource dataSource;

  @Test
  void chamadaSemEstadoAceitaOMesmoTokenSemSessao() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var conta = criarConta(sessao, "Sem estado", new BigDecimal("10.00"), "2026-01-01");

    try (var cliente = conectarSemEstado(token.segredo())) {
      var contas = json(chamar(cliente, "listar_contas", Map.of()));
      assertEquals(1, contas.get("contas").size());
      assertEquals(conta.toString(), contas.at("/contas/0/id").asText());
    }
  }

  @Test
  void escopoRemovidoNoBancoBloqueiaAsFerramentasDoToken() throws SQLException {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    criarConta(sessao, "Antes da revogacao", BigDecimal.ZERO, "2026-01-01");

    try (var cliente = conectar(token.segredo())) {
      assertFalse(chamar(cliente, "listar_contas", Map.of()).isError());
    }

    removerEscopo(token.id());

    try (var cliente = conectar(token.segredo())) {
      var resposta = chamar(cliente, "listar_contas", Map.of());
      assertTrue(resposta.isError());
      assertEquals(
          "O token de acesso nao possui o escopo financas:leitura.", McpTestes.texto(resposta));
    }
  }

  @Test
  void argumentoDesconhecidoEhRecusadoComOsNomesAceitos() {
    var token = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      var resposta = chamar(cliente, "resumir_transacoes", Map.of("mes", "2026-05"));
      assertTrue(resposta.isError());
      assertTrue(McpTestes.texto(resposta).contains("inicio"), McpTestes.texto(resposta));
    }
  }

  @Test
  void logsDaFerramentaNaoTrazemArgumentosNemSegredo() {
    var sessao = cadastrarUsuario(email(), "America/Sao_Paulo");
    var token = criarToken(sessao);
    var contaSecreta = UUID.randomUUID();
    var registros = new CopyOnWriteArrayList<LogRecord>();
    var captura =
        new Handler() {
          @Override
          public void publish(LogRecord registro) {
            registros.add(registro);
          }

          @Override
          public void flush() {}

          @Override
          public void close() {}
        };
    var logger = Logger.getLogger("");
    logger.addHandler(captura);
    try (var cliente = conectar(token.segredo())) {
      chamar(
          cliente,
          "consultar_transacoes",
          corpo(
              "inicio", "2026-05", "fim", "2026-05", "contaIds", List.of(contaSecreta.toString())));
      chamar(cliente, "consultar_saldos", Map.of("data", "-5000-01-01"));
    } finally {
      logger.removeHandler(captura);
    }

    var conteudo =
        registros.stream()
            .map(
                registro ->
                    registro.getMessage()
                        + " "
                        + (registro.getParameters() == null
                            ? ""
                            : List.of(registro.getParameters()).toString()))
            .reduce("", (a, b) -> a + "\n" + b);
    assertTrue(conteudo.contains("consultar_transacoes"), conteudo);
    assertFalse(conteudo.contains(contaSecreta.toString()), conteudo);
    assertFalse(conteudo.contains(token.segredo()), conteudo);
    assertFalse(conteudo.contains("contaIds"), conteudo);
    assertFalse(conteudo.contains("2026-05"), conteudo);
    assertFalse(conteudo.contains("5001-01-01"), conteudo);
  }

  private void removerEscopo(UUID tokenId) throws SQLException {
    try (var conexao = dataSource.getConnection();
        var comando =
            conexao.prepareStatement("DELETE FROM TB012_TOKEN_ACESSO_ESCOPO WHERE ID_TOKEN = ?")) {
      comando.setObject(1, tokenId);
      assertEquals(1, comando.executeUpdate());
    }
  }

  private static String email() {
    return "seguranca-mcp-" + UUID.randomUUID() + "@example.com";
  }
}
