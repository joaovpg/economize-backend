package com.joaovpg.economize.orcamento.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

class PeriodoOrcamentoTest {
  @Test
  void periodoMensalContemApenasOMesDaData() {
    var periodo = PeriodoOrcamento.referente(YearMonth.of(2026, 1), 1, LocalDate.of(2026, 3, 15));

    assertEquals(YearMonth.of(2026, 3), periodo.mesInicial());
    assertEquals(YearMonth.of(2026, 3), periodo.mesFinal());
  }

  @Test
  void periodoBimestralUsaOsDoisMesesDoBloco() {
    var inicio = YearMonth.of(2026, 1);

    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 2, LocalDate.of(2026, 3, 1)),
        YearMonth.of(2026, 3),
        YearMonth.of(2026, 4));
    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 2, LocalDate.of(2026, 4, 30)),
        YearMonth.of(2026, 3),
        YearMonth.of(2026, 4));
    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 2, LocalDate.of(2026, 5, 1)),
        YearMonth.of(2026, 5),
        YearMonth.of(2026, 6));
  }

  @Test
  void periodoTrimestralRespeitaPrimeiroEUltimoMesDoBloco() {
    var inicio = YearMonth.of(2026, 1);

    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 3, LocalDate.of(2026, 1, 1)),
        YearMonth.of(2026, 1),
        YearMonth.of(2026, 3));
    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 3, LocalDate.of(2026, 3, 31)),
        YearMonth.of(2026, 1),
        YearMonth.of(2026, 3));
    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 3, LocalDate.of(2026, 4, 1)),
        YearMonth.of(2026, 4),
        YearMonth.of(2026, 6));
  }

  @Test
  void periodoSemestralComecaNoProximoBlocoDeSeisMeses() {
    assertPeriodo(
        PeriodoOrcamento.referente(YearMonth.of(2026, 1), 6, LocalDate.of(2026, 7, 1)),
        YearMonth.of(2026, 7),
        YearMonth.of(2026, 12));
  }

  @Test
  void periodoAnualAtravessaAViradaDoAno() {
    var inicio = YearMonth.of(2026, 1);

    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 12, LocalDate.of(2026, 12, 31)),
        YearMonth.of(2026, 1),
        YearMonth.of(2026, 12));
    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 12, LocalDate.of(2027, 1, 1)),
        YearMonth.of(2027, 1),
        YearMonth.of(2027, 12));
  }

  @Test
  void periodoPersonalizadoUsaQuantidadeDeMesesInformada() {
    var inicio = YearMonth.of(2026, 2);

    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 4, LocalDate.of(2026, 5, 31)),
        YearMonth.of(2026, 2),
        YearMonth.of(2026, 5));
    assertPeriodo(
        PeriodoOrcamento.referente(inicio, 4, LocalDate.of(2026, 6, 1)),
        YearMonth.of(2026, 6),
        YearMonth.of(2026, 9));
  }

  @Test
  void periodoTrimestralComInicioEmNovembroCruzaOAno() {
    assertPeriodo(
        PeriodoOrcamento.referente(YearMonth.of(2026, 11), 3, LocalDate.of(2027, 1, 15)),
        YearMonth.of(2026, 11),
        YearMonth.of(2027, 1));
  }

  @Test
  void orcamentoFuturoUsaOPrimeiroPeriodoComoReferencia() {
    assertPeriodo(
        PeriodoOrcamento.referente(YearMonth.of(2027, 3), 3, LocalDate.of(2026, 12, 31)),
        YearMonth.of(2027, 3),
        YearMonth.of(2027, 5));
  }

  @Test
  void mesInicialDoOrcamentoIniciaOPrimeiroPeriodo() {
    assertPeriodo(
        PeriodoOrcamento.referente(YearMonth.of(2026, 5), 2, LocalDate.of(2026, 5, 1)),
        YearMonth.of(2026, 5),
        YearMonth.of(2026, 6));
  }

  @Test
  void rejeitaQuantidadeDeMesesForaDoIntervaloDeUmADoze() {
    assertThrows(
        IllegalArgumentException.class,
        () -> PeriodoOrcamento.referente(YearMonth.of(2026, 1), 0, LocalDate.of(2026, 1, 1)));
    assertThrows(
        IllegalArgumentException.class,
        () -> PeriodoOrcamento.referente(YearMonth.of(2026, 1), 13, LocalDate.of(2026, 1, 1)));
  }

  @Test
  void historicoRetornaOPeriodoDoAteEOsAnterioresEmOrdemCronologica() {
    var historico = PeriodoOrcamento.historico(YearMonth.of(2026, 1), 2, YearMonth.of(2026, 5), 3);

    assertEquals(3, historico.size());
    assertPeriodo(historico.get(0), YearMonth.of(2026, 1), YearMonth.of(2026, 2));
    assertPeriodo(historico.get(1), YearMonth.of(2026, 3), YearMonth.of(2026, 4));
    assertPeriodo(historico.get(2), YearMonth.of(2026, 5), YearMonth.of(2026, 6));
  }

  @Test
  void historicoCortaPeriodosAntesDoMesInicial() {
    var historico = PeriodoOrcamento.historico(YearMonth.of(2026, 3), 3, YearMonth.of(2026, 4), 6);

    assertEquals(1, historico.size());
    assertPeriodo(historico.getFirst(), YearMonth.of(2026, 3), YearMonth.of(2026, 5));
  }

  @Test
  void historicoComAteAnteriorAoMesInicialEVazio() {
    assertEquals(
        List.of(), PeriodoOrcamento.historico(YearMonth.of(2026, 3), 1, YearMonth.of(2026, 2), 6));
  }

  @Test
  void historicoAteExatamenteNoMesInicialRetornaOPrimeiroPeriodo() {
    var historico = PeriodoOrcamento.historico(YearMonth.of(2026, 3), 3, YearMonth.of(2026, 3), 2);

    assertEquals(1, historico.size());
    assertPeriodo(historico.getFirst(), YearMonth.of(2026, 3), YearMonth.of(2026, 5));
  }

  @Test
  void historicoAtravessaAViradaDoAno() {
    var historico = PeriodoOrcamento.historico(YearMonth.of(2026, 1), 1, YearMonth.of(2027, 2), 3);

    assertEquals(3, historico.size());
    assertPeriodo(historico.get(0), YearMonth.of(2026, 12), YearMonth.of(2026, 12));
    assertPeriodo(historico.get(1), YearMonth.of(2027, 1), YearMonth.of(2027, 1));
    assertPeriodo(historico.get(2), YearMonth.of(2027, 2), YearMonth.of(2027, 2));
  }

  @Test
  void historicoComAteFuturoUsaOPeriodoQueOContemEsseMes() {
    var historico = PeriodoOrcamento.historico(YearMonth.of(2026, 1), 3, YearMonth.of(2027, 3), 1);

    assertEquals(1, historico.size());
    assertPeriodo(historico.getFirst(), YearMonth.of(2027, 1), YearMonth.of(2027, 3));
  }

  @Test
  void historicoRejeitaQuantidadeDePeriodosMenorQueUm() {
    assertThrows(
        IllegalArgumentException.class,
        () -> PeriodoOrcamento.historico(YearMonth.of(2026, 1), 1, YearMonth.of(2026, 1), 0));
  }

  private static void assertPeriodo(PeriodoOrcamento periodo, YearMonth inicio, YearMonth fim) {
    assertEquals(inicio, periodo.mesInicial());
    assertEquals(fim, periodo.mesFinal());
  }
}
