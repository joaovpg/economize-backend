package com.joaovpg.economize.orcamento;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class OrcamentoCategoriaId implements Serializable {
  @Column(name = "ID_ORCAMENTO", nullable = false)
  private UUID orcamentoId;

  @Column(name = "ID_CATEGORIA", nullable = false)
  private UUID categoriaId;
}
