package com.joaovpg.economize.categoria.domain;

import java.util.Set;
import java.util.UUID;

/**
 * Selecao de receitas e despesas por Categoria. Os criterios se somam: {@code categoriaIds} aceita
 * as Categorias listadas e {@code semCategoria} aceita as que nao possuem Categoria. Sem nenhum
 * criterio, tudo e aceito.
 */
public record FiltroCategoria(Set<UUID> categoriaIds, boolean semCategoria) {
  public static FiltroCategoria semRestricao() {
    return new FiltroCategoria(Set.of(), false);
  }

  public static FiltroCategoria das(Set<UUID> categoriaIds) {
    return new FiltroCategoria(categoriaIds, false);
  }

  public boolean restrito() {
    return semCategoria || !categoriaIds.isEmpty();
  }

  public boolean aceita(UUID categoriaId) {
    if (!restrito()) {
      return true;
    }
    return categoriaId == null ? semCategoria : categoriaIds.contains(categoriaId);
  }
}
