package com.joaovpg.economize.orcamento.domain;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Periodo do orcamento: N meses consecutivos a partir do mes inicial do Orcamento (ADR 0016).
 * Logica pura, sem I/O; os extremos sao inclusivos.
 */
public record PeriodoOrcamento(YearMonth mesInicial, YearMonth mesFinal) {
  public static final int MESES_POR_PERIODO_MINIMO = 1;
  public static final int MESES_POR_PERIODO_MAXIMO = 12;
  public static final int QUANTIDADE_PERIODOS_MINIMA = 1;
  public static final int QUANTIDADE_PERIODOS_MAXIMA = 12;
  public static final int QUANTIDADE_PERIODOS_PADRAO = 6;

  public PeriodoOrcamento {
    if (mesFinal.isBefore(mesInicial)) {
      throw new IllegalArgumentException("Periodo deve terminar depois do inicio");
    }
  }

  /**
   * Periodo que contem a data de referencia. Quando o Orcamento ainda nao comecou, devolve o
   * primeiro periodo.
   */
  public static PeriodoOrcamento referente(
      YearMonth mesInicialOrcamento, int mesesPorPeriodo, LocalDate data) {
    validarMesesPorPeriodo(mesesPorPeriodo);

    var mesReferencia = YearMonth.from(data);
    var indice =
        mesReferencia.isBefore(mesInicialOrcamento)
            ? 0
            : indiceDoMes(mesInicialOrcamento, mesesPorPeriodo, mesReferencia);
    return doIndice(mesInicialOrcamento, mesesPorPeriodo, indice);
  }

  /**
   * Historico de Periodos: o periodo que contem {@code ate} e os {@code quantidade - 1} anteriores,
   * em ordem cronologica. Nao ha periodos antes do mes inicial; quando {@code ate} e anterior a
   * ele, a lista e vazia.
   */
  public static List<PeriodoOrcamento> historico(
      YearMonth mesInicialOrcamento, int mesesPorPeriodo, YearMonth ate, int quantidade) {
    validarMesesPorPeriodo(mesesPorPeriodo);
    if (quantidade < 1) {
      throw new IllegalArgumentException("Quantidade de periodos deve ser positiva");
    }
    if (ate.isBefore(mesInicialOrcamento)) {
      return List.of();
    }

    var indiceAte = indiceDoMes(mesInicialOrcamento, mesesPorPeriodo, ate);
    var indicePrimeiro = Math.max(0L, indiceAte - (quantidade - 1L));
    var periodos = new ArrayList<PeriodoOrcamento>();
    for (var indice = indicePrimeiro; indice <= indiceAte; indice++) {
      periodos.add(doIndice(mesInicialOrcamento, mesesPorPeriodo, indice));
    }
    return periodos;
  }

  private static void validarMesesPorPeriodo(int mesesPorPeriodo) {
    if (mesesPorPeriodo < MESES_POR_PERIODO_MINIMO || mesesPorPeriodo > MESES_POR_PERIODO_MAXIMO) {
      throw new IllegalArgumentException(
          "Meses por periodo deve estar entre %d e %d"
              .formatted(MESES_POR_PERIODO_MINIMO, MESES_POR_PERIODO_MAXIMO));
    }
  }

  private static long indiceDoMes(
      YearMonth mesInicialOrcamento, int mesesPorPeriodo, YearMonth mes) {
    return mesInicialOrcamento.until(mes, ChronoUnit.MONTHS) / mesesPorPeriodo;
  }

  private static PeriodoOrcamento doIndice(
      YearMonth mesInicialOrcamento, int mesesPorPeriodo, long indice) {
    var inicio = mesInicialOrcamento.plusMonths(indice * mesesPorPeriodo);
    return new PeriodoOrcamento(inicio, inicio.plusMonths(mesesPorPeriodo - 1L));
  }
}
