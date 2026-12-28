package com.joaovpg.economize.transacao.mcp.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Saldos ao fim de {@code data}, no formato AAAA-MM-DD. */
public record SaldosResposta(String data, List<SaldoContaResposta> contas, BigDecimal total) {

  public record SaldoContaResposta(UUID id, String nome, boolean ativo, BigDecimal saldo) {}
}
