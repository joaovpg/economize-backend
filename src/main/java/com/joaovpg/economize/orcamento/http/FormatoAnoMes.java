package com.joaovpg.economize.orcamento.http;

/**
 * Formato yyyy-MM aceito pela API de Orcamentos, usado nos DTOs, no Resource e no contrato OpenAPI.
 */
public final class FormatoAnoMes {
  /** Expressao regular de correspondencia completa para yyyy-MM. */
  public static final String REGEX = "[0-9]{4}-(0[1-9]|1[0-2])";

  private FormatoAnoMes() {}
}
