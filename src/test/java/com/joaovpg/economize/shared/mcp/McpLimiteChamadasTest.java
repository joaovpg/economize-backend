package com.joaovpg.economize.shared.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.texto;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(LimiteChamadasProfile.class)
class McpLimiteChamadasTest {

  @Test
  void excedeLimiteDoTokenSemBloquearOutroToken() {
    var token = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));
    var outro = criarToken(cadastrarUsuario(email(), "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      assertFalse(chamar(cliente, "listar_contas", Map.of()).isError());
      assertFalse(chamar(cliente, "listar_contas", Map.of()).isError());

      var excedida = chamar(cliente, "listar_contas", Map.of());
      assertTrue(excedida.isError());
      assertTrue(texto(excedida).startsWith("Limite de chamadas excedido"), texto(excedida));
    }

    try (var cliente = conectar(outro.segredo())) {
      assertFalse(chamar(cliente, "listar_contas", Map.of()).isError());
    }
  }

  private static String email() {
    return "limite-mcp-" + UUID.randomUUID() + "@example.com";
  }
}
