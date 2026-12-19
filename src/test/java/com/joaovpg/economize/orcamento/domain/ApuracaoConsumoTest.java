package com.joaovpg.economize.orcamento.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.joaovpg.economize.orcamento.domain.ApuracaoConsumo.Despesa;
import com.joaovpg.economize.transacao.domain.SituacaoTransacao;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApuracaoConsumoTest {
  private static final PeriodoOrcamento PERIODO =
      new PeriodoOrcamento(YearMonth.of(2026, 1), YearMonth.of(2026, 3));
  private final UUID restaurantes = UUID.randomUUID();
  private final UUID mercado = UUID.randomUUID();

  @Test
  void despesaEfetivadaCompoeRealizadoEPlanejadaCompoePlanejado() {
    var consumo =
        ApuracaoConsumo.apurar(
            Set.of(restaurantes),
            PERIODO,
            List.of(
                new Despesa(
                    restaurantes,
                    LocalDate.of(2026, 1, 10),
                    SituacaoTransacao.EFETIVADA,
                    new BigDecimal("120.00")),
                new Despesa(
                    restaurantes,
                    LocalDate.of(2026, 2, 5),
                    SituacaoTransacao.PLANEJADA,
                    new BigDecimal("80.50"))));

    assertEquals(0, new BigDecimal("120.00").compareTo(consumo.realizado()));
    assertEquals(0, new BigDecimal("80.50").compareTo(consumo.planejado()));
    assertEquals(0, new BigDecimal("200.50").compareTo(consumo.consumido()));
  }

  @Test
  void ignoraCategoriasForaDoConjunto() {
    var consumo =
        ApuracaoConsumo.apurar(
            Set.of(restaurantes),
            PERIODO,
            List.of(
                new Despesa(
                    mercado,
                    LocalDate.of(2026, 1, 10),
                    SituacaoTransacao.EFETIVADA,
                    new BigDecimal("300.00"))));

    assertEquals(0, BigDecimal.ZERO.compareTo(consumo.consumido()));
  }

  @Test
  void incluiPrimeiroEUltimoDiaDoPeriodoEIgnoraDatasVizinhas() {
    var consumo =
        ApuracaoConsumo.apurar(
            Set.of(restaurantes),
            PERIODO,
            List.of(
                despesa(LocalDate.of(2025, 12, 31)),
                despesa(LocalDate.of(2026, 1, 1)),
                despesa(LocalDate.of(2026, 3, 31)),
                despesa(LocalDate.of(2026, 4, 1))));

    assertEquals(0, new BigDecimal("20.00").compareTo(consumo.planejado()));
    assertEquals(0, BigDecimal.ZERO.compareTo(consumo.realizado()));
  }

  private Despesa despesa(LocalDate data) {
    return new Despesa(restaurantes, data, SituacaoTransacao.PLANEJADA, new BigDecimal("10.00"));
  }
}
