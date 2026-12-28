package com.joaovpg.economize.conta.mcp.dto;

import java.util.List;
import java.util.UUID;

public record ListagemContasResposta(List<ContaResposta> contas) {

  public record ContaResposta(UUID id, String nome, String moeda, boolean ativo) {}
}
