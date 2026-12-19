package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.orcamento.Orcamento;
import com.joaovpg.economize.orcamento.domain.ApuracaoConsumo;
import com.joaovpg.economize.orcamento.domain.PeriodoOrcamento;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record OrcamentoResultado(
    UUID id,
    String nome,
    BigDecimal valorLimite,
    int mesesPorPeriodo,
    YearMonth mesInicial,
    List<CategoriaResultado> categorias,
    PeriodoResultado periodoReferencia) {

  /** Monta o resultado com o Periodo de referencia e o consumo ja apurados. */
  public static OrcamentoResultado de(Orcamento orcamento, PeriodoResultado periodoReferencia) {
    var mesInicial = YearMonth.from(orcamento.getMesInicial());
    var categorias =
        orcamento.getCategorias().stream()
            .map(
                associacao ->
                    new CategoriaResultado(
                        associacao.getId().getCategoriaId(),
                        associacao.getCategoria().getNome(),
                        associacao.getCategoria().isAtivo()))
            .sorted(
                Comparator.comparing(CategoriaResultado::nome, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(CategoriaResultado::id))
            .toList();
    return new OrcamentoResultado(
        orcamento.getId(),
        orcamento.getNome(),
        orcamento.getValorLimite(),
        orcamento.getMesesPorPeriodo(),
        mesInicial,
        categorias,
        periodoReferencia);
  }

  public record CategoriaResultado(UUID id, String nome, boolean ativo) {}

  public record PeriodoResultado(
      YearMonth mesInicial,
      YearMonth mesFinal,
      BigDecimal valorLimite,
      BigDecimal realizado,
      BigDecimal planejado,
      BigDecimal consumido,
      BigDecimal disponivel,
      boolean excedido) {

    /** Periodo com o consumo apurado; o disponivel pode ser negativo. */
    public static PeriodoResultado de(
        PeriodoOrcamento periodo, BigDecimal valorLimite, ApuracaoConsumo.Consumo consumo) {
      var consumido = consumo.consumido();
      return new PeriodoResultado(
          periodo.mesInicial(),
          periodo.mesFinal(),
          valorLimite,
          consumo.realizado(),
          consumo.planejado(),
          consumido,
          valorLimite.subtract(consumido),
          consumido.compareTo(valorLimite) > 0);
    }
  }
}
