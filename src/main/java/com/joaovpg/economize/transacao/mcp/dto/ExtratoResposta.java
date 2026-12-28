package com.joaovpg.economize.transacao.mcp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ExtratoResposta(
    PeriodoResposta periodo,
    List<ItemResposta> itens,
    int pagina,
    int totalItens,
    boolean temProximaPagina) {

  /**
   * Item do extrato, com valor assinado. Campos sem valor sao omitidos: o tipo em Transferencia e
   * saldo inicial, que nao sao receita nem despesa; a situacao no saldo inicial; o id em
   * ocorrencias virtuais.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record ItemResposta(
      String data,
      String descricao,
      BigDecimal valor,
      String tipo,
      String situacao,
      String origem,
      UUID id,
      ReferenciaResposta conta,
      ReferenciaResposta categoria,
      ReferenciaResposta contaContraparte,
      Integer numeroParcela,
      Integer totalParcelas) {}
}
