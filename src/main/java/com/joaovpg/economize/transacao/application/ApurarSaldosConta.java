package com.joaovpg.economize.transacao.application;

import com.joaovpg.economize.conta.ContaFinanceira;
import com.joaovpg.economize.transacao.TransacaoRepository;
import com.joaovpg.economize.transferencia.TransferenciaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Saldo de cada Conta financeira ao fim de uma data, pelas regras do Saldo de abertura (ADR 0017).
 */
@ApplicationScoped
public class ApurarSaldosConta {
  private static final int ESCALA_MONETARIA = 4;

  private final TransacaoRepository transacaoRepository;
  private final TransferenciaRepository transferenciaRepository;
  private final ProjetarOcorrenciasRecorrentes projetarOcorrencias;

  public ApurarSaldosConta(
      TransacaoRepository transacaoRepository,
      TransferenciaRepository transferenciaRepository,
      ProjetarOcorrenciasRecorrentes projetarOcorrencias) {
    this.transacaoRepository = transacaoRepository;
    this.transferenciaRepository = transferenciaRepository;
    this.projetarOcorrencias = projetarOcorrencias;
  }

  /**
   * Saldo de cada conta ao fim de {@code data}, incluindo os movimentos dessa data. Conta cujo
   * saldo inicial comeca depois de {@code data} entra com saldo inicial zero. Sem filtros de
   * Categoria ou Transferencia.
   */
  public List<SaldoAberturaConta> ate(
      UUID usuarioId, List<ContaFinanceira> contas, Set<UUID> contaIds, LocalDate data) {
    var impactos =
        new HashMap<>(
            transacaoRepository.somarImpactoSimplesPorContaAte(usuarioId, data, contaIds));
    transferenciaRepository
        .somarImpactoPorContaAte(usuarioId, data, contaIds)
        .forEach((contaId, valor) -> impactos.merge(contaId, valor, BigDecimal::add));
    projetarOcorrencias
        .ate(usuarioId, data, contaIds)
        .forEach(
            ocorrencia ->
                impactos.merge(ocorrencia.contaId(), ocorrencia.valor(), BigDecimal::add));

    return contas.stream().map(conta -> saldo(conta, impactos, data)).toList();
  }

  /** Soma dos saldos informados, na escala monetaria. */
  public BigDecimal total(List<SaldoAberturaConta> saldos) {
    return monetario(
        saldos.stream()
            .map(SaldoAberturaConta::saldoAbertura)
            .reduce(BigDecimal.ZERO, BigDecimal::add));
  }

  private SaldoAberturaConta saldo(
      ContaFinanceira conta, Map<UUID, BigDecimal> impactos, LocalDate data) {
    var saldoInicial =
        conta.getDataSaldoInicial().isAfter(data) ? BigDecimal.ZERO : conta.getSaldoInicial();
    var impacto = impactos.getOrDefault(conta.getId(), BigDecimal.ZERO);
    return new SaldoAberturaConta(conta.getId(), monetario(saldoInicial.add(impacto)));
  }

  private BigDecimal monetario(BigDecimal valor) {
    return valor.setScale(ESCALA_MONETARIA, RoundingMode.UNNECESSARY);
  }
}
