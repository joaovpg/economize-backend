package com.joaovpg.economize.tokenacesso;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class TokenAcessoRepository implements PanacheRepositoryBase<TokenAcesso, UUID> {
  public Optional<TokenAcesso> buscarPorHash(String hash) {
    return find("hash", hash).firstResultOptional();
  }

  public Optional<TokenAcesso> buscarDoUsuarioParaEdicao(UUID tokenId, UUID usuarioId) {
    return find("id = ?1 and usuario.id = ?2", tokenId, usuarioId)
        .withLock(LockModeType.PESSIMISTIC_WRITE)
        .firstResultOptional();
  }

  public List<TokenAcesso> listarDoUsuario(UUID usuarioId) {
    return list("usuario.id = ?1 order by criadoEm desc, id desc", usuarioId);
  }

  /** Tokens que ainda podem autenticar: nao revogados e com expiracao posterior ao instante. */
  public long contarAtivosDoUsuario(UUID usuarioId, Instant agora) {
    return count("usuario.id = ?1 and revogadoEm is null and expiraEm > ?2", usuarioId, agora);
  }

  /**
   * Grava o ultimo uso somente se ainda nao houver registro ou se o anterior for anterior ao
   * limite. Update em massa: nao altera VER_REGISTRO, que e reservado para edicoes do Token.
   */
  public int registrarUso(UUID tokenId, Instant agora, Instant limite) {
    return update(
        "ultimoUsoEm = ?1 where id = ?2 and (ultimoUsoEm is null or ultimoUsoEm < ?3)",
        agora,
        tokenId,
        limite);
  }
}
