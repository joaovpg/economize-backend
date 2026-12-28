package com.joaovpg.economize.tokenacesso.domain;

import java.time.Instant;

public enum SituacaoTokenAcesso {
  ATIVO,
  EXPIRADO,
  REVOGADO;

  /**
   * Revogacao prevalece sobre expiracao. Um token e ativo enquanto expira depois do instante atual.
   */
  public static SituacaoTokenAcesso de(Instant revogadoEm, Instant expiraEm, Instant agora) {
    if (revogadoEm != null) {
      return REVOGADO;
    }
    return expiraEm.isAfter(agora) ? ATIVO : EXPIRADO;
  }
}
