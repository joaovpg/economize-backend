package com.joaovpg.economize.tokenacesso.application;

import com.joaovpg.economize.tokenacesso.TokenAcessoRepository;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.UUID;

/** Revoga o token preservando o registro. Repetir a revogacao mantem a primeira data. */
@ApplicationScoped
public class RevogarTokenAcesso {
  private final UsuarioRepository usuarioRepository;
  private final TokenAcessoRepository tokenAcessoRepository;

  public RevogarTokenAcesso(
      UsuarioRepository usuarioRepository, TokenAcessoRepository tokenAcessoRepository) {
    this.usuarioRepository = usuarioRepository;
    this.tokenAcessoRepository = tokenAcessoRepository;
  }

  @Transactional
  public void executar(UUID usuarioId, UUID tokenId) {
    usuarioRepository
        .buscarAtivo(usuarioId)
        .orElseThrow(TokenAcessoValidacao::usuarioNaoEncontrado);
    var token =
        tokenAcessoRepository
            .buscarDoUsuarioParaEdicao(tokenId, usuarioId)
            .orElseThrow(TokenAcessoValidacao::tokenNaoEncontrado);
    if (token.getRevogadoEm() == null) {
      token.setRevogadoEm(Instant.now());
    }
  }
}
