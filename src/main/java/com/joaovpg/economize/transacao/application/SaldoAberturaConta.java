package com.joaovpg.economize.transacao.application;

import java.math.BigDecimal;
import java.util.UUID;

public record SaldoAberturaConta(UUID contaId, BigDecimal saldoAbertura) {}
