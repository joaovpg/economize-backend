package com.joaovpg.economize.orcamento.mcp.dto;

import java.math.BigDecimal;

/** Periodo do orcamento com o consumo apurado; o disponivel pode ser negativo. */
public record PeriodoOrcamentoResposta(
    String mesInicial,
    String mesFinal,
    BigDecimal limite,
    BigDecimal realizado,
    BigDecimal planejado,
    BigDecimal consumido,
    BigDecimal disponivel,
    boolean excedido) {}
