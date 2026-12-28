package com.joaovpg.economize.shared.mcp;

import static com.joaovpg.economize.shared.mcp.McpTestes.cadastrarUsuario;
import static com.joaovpg.economize.shared.mcp.McpTestes.chamar;
import static com.joaovpg.economize.shared.mcp.McpTestes.conectar;
import static com.joaovpg.economize.shared.mcp.McpTestes.criarToken;
import static com.joaovpg.economize.shared.mcp.McpTestes.texto;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(McpTempoLimiteTest.TempoMinimo.class)
class McpTempoLimiteTest {

  @Test
  void consultaQueExcedeOTempoLimiteDevolveErroDaFerramenta() {
    var email = "tempo-mcp-" + UUID.randomUUID() + "@example.com";
    var token = criarToken(cadastrarUsuario(email, "America/Sao_Paulo"));

    try (var cliente = conectar(token.segredo())) {
      var resposta = chamar(cliente, "resumir_transacoes", Map.of());
      assertTrue(resposta.isError(), () -> texto(resposta));
      assertEquals("A consulta excedeu o tempo limite. Tente novamente.", texto(resposta));
    }
  }

  /** Um milissegundo somente nas ferramentas de transacoes, para nao afetar o preparo dos dados. */
  public static class TempoMinimo implements QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
      return Map.of("com.joaovpg.economize.transacao.mcp.TransacaoFerramentas/Timeout/value", "1");
    }
  }
}
