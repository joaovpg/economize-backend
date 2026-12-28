package com.joaovpg.economize.tokenacesso.security;

import io.quarkus.security.identity.request.BaseAuthenticationRequest;

public class AutenticacaoTokenAcessoRequest extends BaseAuthenticationRequest {
  private final String segredo;

  public AutenticacaoTokenAcessoRequest(String segredo) {
    this.segredo = segredo;
  }

  public String segredo() {
    return segredo;
  }

  @Override
  public String toString() {
    return "AutenticacaoTokenAcessoRequest[segredo=***]";
  }
}
