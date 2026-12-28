package com.joaovpg.economize.tokenacesso.domain;

import java.util.Arrays;
import java.util.Optional;

public enum EscopoTokenAcesso {
  FINANCAS_LEITURA("financas:leitura");

  private final String valor;

  EscopoTokenAcesso(String valor) {
    this.valor = valor;
  }

  /** Valor publico do escopo, usado na API e persistido. */
  public String valor() {
    return valor;
  }

  public static Optional<EscopoTokenAcesso> porValor(String valor) {
    return Arrays.stream(values()).filter(escopo -> escopo.valor.equals(valor)).findFirst();
  }
}
