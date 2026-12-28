package com.joaovpg.economize.shared.http.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RotasMcpTest {
  @Test
  void reconheceMcpESubcaminhos() {
    assertTrue(RotasMcp.ehRotaMcp("/mcp"));
    assertTrue(RotasMcp.ehRotaMcp("/mcp/"));
    assertTrue(RotasMcp.ehRotaMcp("/mcp/ferramentas"));
  }

  @Test
  void naoConfundeOutrosCaminhosComOMcp() {
    assertFalse(RotasMcp.ehRotaMcp("/mcpx"));
    assertFalse(RotasMcp.ehRotaMcp("/mcp-outro"));
    assertFalse(RotasMcp.ehRotaMcp("/api/mcp"));
    assertFalse(RotasMcp.ehRotaMcp("/api/orcamentos"));
    assertFalse(RotasMcp.ehRotaMcp("/"));
  }
}
