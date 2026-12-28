package com.joaovpg.economize.tokenacesso.application;

import com.joaovpg.economize.shared.exception.AutenticacaoException;
import com.joaovpg.economize.tokenacesso.TokenAcessoRepository;
import com.joaovpg.economize.tokenacesso.domain.EscopoTokenAcesso;
import com.joaovpg.economize.tokenacesso.domain.SegredoTokenAcesso;
import com.joaovpg.economize.tokenacesso.domain.SituacaoTokenAcesso;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class AutenticarTokenAcesso {
  private static final Duration INTERVALO_REGISTRO_USO = Duration.ofMinutes(5);

  private final TokenAcessoRepository tokenAcessoRepository;

  public AutenticarTokenAcesso(TokenAcessoRepository tokenAcessoRepository) {
    this.tokenAcessoRepository = tokenAcessoRepository;
  }

  /**
   * Valida o segredo a cada requisicao: token desconhecido, revogado, expirado ou de Usuario
   * inativo falham da mesma forma, sem revelar qual condicao ocorreu.
   */
  @Transactional
  public Resultado executar(Comando comando) {
    var agora = Instant.now();
    var token =
        tokenAcessoRepository
            .buscarPorHash(SegredoTokenAcesso.hashDe(comando.segredo()))
            .filter(
                candidato ->
                    SituacaoTokenAcesso.de(
                            candidato.getRevogadoEm(), candidato.getExpiraEm(), agora)
                        == SituacaoTokenAcesso.ATIVO)
            .filter(candidato -> candidato.getUsuario().isAtivo())
            .orElseThrow(
                () ->
                    new AutenticacaoException("TOKEN_ACESSO_INVALIDO", "Token de acesso invalido"));

    tokenAcessoRepository.registrarUso(token.getId(), agora, agora.minus(INTERVALO_REGISTRO_USO));

    var escopos =
        token.getEscopos().stream()
            .map(valor -> EscopoTokenAcesso.porValor(valor).orElseThrow())
            .toList();
    return new Resultado(token.getUsuario().getId(), token.getId(), escopos);
  }

  public record Comando(String segredo) {
    @Override
    public String toString() {
      return "Comando[segredo=***]";
    }
  }

  public record Resultado(UUID usuarioId, UUID tokenId, List<EscopoTokenAcesso> escopos) {}
}
