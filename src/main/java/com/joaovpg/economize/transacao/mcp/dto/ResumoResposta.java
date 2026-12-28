package com.joaovpg.economize.transacao.mcp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Valores monetarios em BRL, com despesas positivas e resultado igual a receitas menos despesas.
 */
public record ResumoResposta(
    PeriodoResposta periodo,
    TotaisResposta totais,
    List<TotaisMesResposta> porMes,
    List<TotaisCategoriaResposta> porCategoria) {

  public record ValoresResposta(BigDecimal realizado, BigDecimal planejado) {}

  public record TotaisResposta(
      ValoresResposta receitas, ValoresResposta despesas, ValoresResposta resultado) {}

  public record TotaisMesResposta(String mes, TotaisResposta totais) {}

  /** Receitas ou despesas zeradas sao omitidas, para a resposta caber no contexto do agente. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record TotaisCategoriaResposta(
      CategoriaResumoResposta categoria,
      ValoresResposta receitas,
      ValoresResposta despesas,
      List<TotaisCategoriaMesResposta> meses) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record TotaisCategoriaMesResposta(
      String mes, ValoresResposta receitas, ValoresResposta despesas) {}

  /** Categoria direta do grupo e a Categoria pai dela. Sem Categoria, id e pai sao omitidos. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record CategoriaResumoResposta(
      UUID id, String nome, UUID categoriaPaiId, String categoriaPaiNome) {}
}
