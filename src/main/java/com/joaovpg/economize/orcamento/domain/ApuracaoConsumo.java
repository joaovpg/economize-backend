package com.joaovpg.economize.orcamento.domain;

import com.joaovpg.economize.transacao.domain.SituacaoTransacao;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Consumo de um Periodo do orcamento a partir de despesas ja projetadas (ADR 0016). Logica pura: as
 * despesas chegam de uma unica leitura e este calculo apenas separa realizado e planejado.
 */
public final class ApuracaoConsumo {
  private ApuracaoConsumo() {}

  /**
   * Soma as despesas das Categorias informadas cuja Data financeira esta no Periodo (extremos
   * inclusivos). Efetivadas compoem o realizado; as demais, o planejado. Valores são positivos.
   */
  public static Consumo apurar(
      Set<UUID> categoriaIds, PeriodoOrcamento periodo, Collection<Despesa> despesas) {
    var realizado = BigDecimal.ZERO;
    var planejado = BigDecimal.ZERO;
    for (var despesa : despesas) {
      if (!categoriaIds.contains(despesa.categoriaId())
          || despesa.dataFinanceira().isBefore(periodo.mesInicial().atDay(1))
          || despesa.dataFinanceira().isAfter(periodo.mesFinal().atEndOfMonth())) {
        continue;
      }
      if (despesa.situacao() == SituacaoTransacao.EFETIVADA) {
        realizado = realizado.add(despesa.valor());
      } else {
        planejado = planejado.add(despesa.valor());
      }
    }
    return new Consumo(realizado, planejado);
  }

  /** Despesa apurada: valor positivo, Categoria e Data financeira. */
  public record Despesa(
      UUID categoriaId, LocalDate dataFinanceira, SituacaoTransacao situacao, BigDecimal valor) {}

  public record Consumo(BigDecimal realizado, BigDecimal planejado) {
    public BigDecimal consumido() {
      return realizado.add(planejado);
    }
  }
}
