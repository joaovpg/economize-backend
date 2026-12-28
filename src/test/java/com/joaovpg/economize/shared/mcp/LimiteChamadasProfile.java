package com.joaovpg.economize.shared.mcp;

import io.quarkus.test.junit.QuarkusTestProfile;
import java.util.Map;

/** Perfil com limite baixo de chamadas MCP por minuto, usado somente pelo teste de limite. */
public class LimiteChamadasProfile implements QuarkusTestProfile {
  @Override
  public Map<String, String> getConfigOverrides() {
    return Map.of("economize.mcp.limite-chamadas-por-minuto", "2");
  }
}
