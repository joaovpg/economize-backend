package com.joaovpg.economize.shared.http.security;

/**
 * Rotas do MCP, autenticadas por Token de acesso pessoal e nunca por cookie de sessao (ADR 0018).
 */
public final class RotasMcp {
  private static final String RAIZ = "/mcp";

  private RotasMcp() {}

  /** Vale para /mcp e tudo abaixo dele, pelo caminho normalizado. /mcpx nao pertence ao MCP. */
  public static boolean ehRotaMcp(String caminhoNormalizado) {
    return caminhoNormalizado.equals(RAIZ) || caminhoNormalizado.startsWith(RAIZ + "/");
  }
}
