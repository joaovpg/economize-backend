package com.joaovpg.economize.tokenacesso.application;

import com.joaovpg.economize.tokenacesso.TokenAcesso;
import com.joaovpg.economize.tokenacesso.domain.EscopoTokenAcesso;
import com.joaovpg.economize.tokenacesso.domain.SituacaoTokenAcesso;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TokenAcessoResultado(
    UUID id,
    String nome,
    String finalToken,
    List<EscopoTokenAcesso> escopos,
    SituacaoTokenAcesso situacao,
    Instant criadoEm,
    Instant expiraEm,
    Instant revogadoEm,
    Instant ultimoUsoEm) {

  public static TokenAcessoResultado de(TokenAcesso token, Instant agora) {
    var escopos =
        token.getEscopos().stream()
            .map(valor -> EscopoTokenAcesso.porValor(valor).orElseThrow())
            .sorted()
            .toList();
    return new TokenAcessoResultado(
        token.getId(),
        token.getNome(),
        token.getFinalToken(),
        escopos,
        SituacaoTokenAcesso.de(token.getRevogadoEm(), token.getExpiraEm(), agora),
        token.getCriadoEm(),
        token.getExpiraEm(),
        token.getRevogadoEm(),
        token.getUltimoUsoEm());
  }
}
