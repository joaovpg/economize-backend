package com.joaovpg.economize.orcamento.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExpansaoCategoriasTest {
  private final UUID alimentacao = UUID.randomUUID();
  private final UUID restaurantes = UUID.randomUUID();
  private final UUID japonesa = UUID.randomUUID();
  private final UUID transporte = UUID.randomUUID();

  /** Hierarquia: Alimentacao > Restaurantes > Japonesa; Transporte sem descendentes. */
  private final Map<UUID, UUID> hierarquia = hierarquia();

  @Test
  void incluiDescendentesDeTodosOsNiveis() {
    assertEquals(
        Set.of(alimentacao, restaurantes, japonesa),
        ExpansaoCategorias.expandir(hierarquia, List.of(alimentacao)));
  }

  @Test
  void naoIncluiAncestraisNemIrmas() {
    assertEquals(
        Set.of(restaurantes, japonesa),
        ExpansaoCategorias.expandir(hierarquia, List.of(restaurantes)));
  }

  @Test
  void selecaoDeCategoriaEDescendenteNaoDuplica() {
    var expandido = ExpansaoCategorias.expandir(hierarquia, List.of(alimentacao, restaurantes));

    assertEquals(Set.of(alimentacao, restaurantes, japonesa), expandido);
  }

  @Test
  void categoriaSemDescendentesFicaSozinha() {
    assertEquals(Set.of(transporte), ExpansaoCategorias.expandir(hierarquia, List.of(transporte)));
  }

  private Map<UUID, UUID> hierarquia() {
    var mapa = new HashMap<UUID, UUID>();
    mapa.put(alimentacao, null);
    mapa.put(restaurantes, alimentacao);
    mapa.put(japonesa, restaurantes);
    mapa.put(transporte, null);
    return mapa;
  }
}
