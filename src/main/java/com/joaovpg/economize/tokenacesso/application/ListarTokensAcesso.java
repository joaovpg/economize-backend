package com.joaovpg.economize.tokenacesso.application;

import com.joaovpg.economize.tokenacesso.TokenAcessoRepository;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class ListarTokensAcesso {
  private final UsuarioRepository usuarioRepository;
  private final TokenAcessoRepository tokenAcessoRepository;

  public ListarTokensAcesso(
      UsuarioRepository usuarioRepository, TokenAcessoRepository tokenAcessoRepository) {
    this.usuarioRepository = usuarioRepository;
    this.tokenAcessoRepository = tokenAcessoRepository;
  }

  /**
   * Todos os tokens do Usuario, inclusive revogados e expirados, do mais recente ao mais antigo.
   */
  @Transactional
  public List<TokenAcessoResultado> executar(UUID usuarioId) {
    usuarioRepository
        .buscarAtivo(usuarioId)
        .orElseThrow(TokenAcessoValidacao::usuarioNaoEncontrado);
    var agora = Instant.now();
    return tokenAcessoRepository.listarDoUsuario(usuarioId).stream()
        .map(token -> TokenAcessoResultado.de(token, agora))
        .toList();
  }
}
