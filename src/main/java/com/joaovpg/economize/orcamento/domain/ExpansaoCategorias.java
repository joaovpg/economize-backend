package com.joaovpg.economize.orcamento.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Expansao das Categorias de um Orcamento para incluir todas as descendentes. Logica pura. */
public final class ExpansaoCategorias {
  private ExpansaoCategorias() {}

  /**
   * Categorias selecionadas mais todas as suas descendentes, segundo a hierarquia informada. {@code
   * categoriaPaiPorId} mapeia cada Categoria ao seu pai, sendo nulo para as raizes.
   */
  public static Set<UUID> expandir(
      Map<UUID, UUID> categoriaPaiPorId, Collection<UUID> selecionadas) {
    var filhasPorPai = new HashMap<UUID, List<UUID>>();
    categoriaPaiPorId.forEach(
        (categoriaId, paiId) -> {
          if (paiId != null) {
            filhasPorPai.computeIfAbsent(paiId, _ -> new ArrayList<>()).add(categoriaId);
          }
        });

    var expandidas = new HashSet<UUID>();
    var pendentes = new ArrayDeque<UUID>(selecionadas);
    while (!pendentes.isEmpty()) {
      var categoriaId = pendentes.pop();
      if (expandidas.add(categoriaId)) {
        pendentes.addAll(filhasPorPai.getOrDefault(categoriaId, List.of()));
      }
    }
    return expandidas;
  }
}
