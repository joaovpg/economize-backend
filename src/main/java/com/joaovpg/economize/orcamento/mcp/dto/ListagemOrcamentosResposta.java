package com.joaovpg.economize.orcamento.mcp.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ListagemOrcamentosResposta(List<OrcamentoResposta> orcamentos) {

  public record OrcamentoResposta(
      UUID id,
      String nome,
      BigDecimal limite,
      int mesesPorPeriodo,
      String mesInicial,
      List<CategoriaOrcamentoResposta> categorias,
      PeriodoOrcamentoResposta periodoReferencia) {}

  public record CategoriaOrcamentoResposta(UUID id, String nome, boolean ativo) {}
}
