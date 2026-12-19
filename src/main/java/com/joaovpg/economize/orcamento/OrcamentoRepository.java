package com.joaovpg.economize.orcamento;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class OrcamentoRepository implements PanacheRepositoryBase<Orcamento, UUID> {
  /**
   * Orcamento do Usuario com trava pessimista para edicao e exclusao. As Categorias sao carregadas
   * sob demanda: um fetch join com FOR UPDATE falha no PostgreSQL sobre o lado nulo do outer join.
   */
  public Optional<Orcamento> buscarDoUsuarioParaEdicao(UUID orcamentoId, UUID usuarioId) {
    return find("id = ?1 and usuario.id = ?2", orcamentoId, usuarioId)
        .withLock(LockModeType.PESSIMISTIC_WRITE)
        .firstResultOptional();
  }

  public Optional<Orcamento> buscarDoUsuario(UUID orcamentoId, UUID usuarioId) {
    return find(
            """
            select o from Orcamento o
            left join fetch o.categorias a
            left join fetch a.categoria
            where o.id = ?1 and o.usuario.id = ?2
            """,
            orcamentoId,
            usuarioId)
        .firstResultOptional();
  }

  public List<Orcamento> listarDoUsuario(UUID usuarioId) {
    return list(
        """
        select o from Orcamento o
        left join fetch o.categorias a
        left join fetch a.categoria
        where o.usuario.id = ?1
        order by lower(o.nome), o.id
        """,
        usuarioId);
  }

  public boolean existeComNome(UUID usuarioId, String nome) {
    return count("usuario.id = ?1 and lower(nome) = lower(?2)", usuarioId, nome) > 0;
  }

  public boolean existeOutroComNome(UUID usuarioId, String nome, UUID ignorarId) {
    return count(
            "usuario.id = ?1 and lower(nome) = lower(?2) and id <> ?3", usuarioId, nome, ignorarId)
        > 0;
  }
}
