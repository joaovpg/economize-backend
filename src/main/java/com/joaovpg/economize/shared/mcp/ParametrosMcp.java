package com.joaovpg.economize.shared.mcp;

import com.joaovpg.economize.shared.exception.ValidacaoException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Converte os parametros textuais das ferramentas. Valor ausente ou em branco vira nulo; formato
 * invalido vira erro de validacao com o formato esperado, sem ecoar o valor recebido.
 */
public final class ParametrosMcp {
  private static final int ANO_MINIMO = 1900;
  private static final int ANO_MAXIMO = 2100;

  private ParametrosMcp() {}

  public static LocalDate data(String campo, String valor) {
    var data = converter(campo, valor, LocalDate::parse, "Use o formato AAAA-MM-DD");
    validarAno(campo, data == null ? null : data.getYear());
    return data;
  }

  public static YearMonth mes(String campo, String valor) {
    var mes = converter(campo, valor, YearMonth::parse, "Use o formato AAAA-MM");
    validarAno(campo, mes == null ? null : mes.getYear());
    return mes;
  }

  public static UUID uuid(String campo, String valor) {
    return converter(campo, valor, UUID::fromString, "Informe um identificador UUID valido");
  }

  /**
   * Item em branco e erro: ignora-lo transformaria um filtro mal preenchido em consulta sem filtro.
   */
  public static List<UUID> uuids(String campo, List<String> valores) {
    if (valores == null) {
      return null;
    }
    if (valores.stream().anyMatch(valor -> valor == null || valor.isBlank())) {
      throw new ValidacaoException(campo, "A lista nao pode ter itens em branco");
    }
    return valores.stream().map(valor -> uuid(campo, valor)).toList();
  }

  /** Anos distantes projetariam ocorrencias recorrentes demais ou excederiam o tipo do banco. */
  private static void validarAno(String campo, Integer ano) {
    if (ano != null && (ano < ANO_MINIMO || ano > ANO_MAXIMO)) {
      throw new ValidacaoException(
          campo, "O ano deve estar entre %d e %d".formatted(ANO_MINIMO, ANO_MAXIMO));
    }
  }

  private static <T> T converter(
      String campo, String valor, Function<String, T> conversor, String mensagem) {
    if (valor == null || valor.isBlank()) {
      return null;
    }
    try {
      return conversor.apply(valor.strip());
    } catch (DateTimeException | IllegalArgumentException exception) {
      throw new ValidacaoException(campo, mensagem);
    }
  }
}
