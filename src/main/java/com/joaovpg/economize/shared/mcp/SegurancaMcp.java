package com.joaovpg.economize.shared.mcp;

import io.quarkus.security.identity.SecurityIdentity;
import java.util.UUID;

public final class SegurancaMcp {
  /**
   * Escopo exigido por todas as ferramentas MCP. Deve ser o valor de
   * EscopoTokenAcesso.FINANCAS_LEITURA.
   */
  public static final String ESCOPO_LEITURA = "financas:leitura";

  /** Atributo da identidade com o ID do Token de acesso pessoal que autenticou a chamada. */
  public static final String ATRIBUTO_TOKEN_ID = "tokenAcessoId";

  private SegurancaMcp() {}

  public static UUID usuarioId(SecurityIdentity identidade) {
    return UUID.fromString(identidade.getPrincipal().getName());
  }

  public static UUID tokenId(SecurityIdentity identidade) {
    String tokenId = identidade.getAttribute(ATRIBUTO_TOKEN_ID);
    return UUID.fromString(tokenId);
  }
}
