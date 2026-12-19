package com.joaovpg.economize.orcamento;

import com.joaovpg.economize.categoria.Categoria;
import com.joaovpg.economize.usuario.Usuario;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "TB010_ORCAMENTO_CATEGORIA")
public class OrcamentoCategoria {
  @EmbeddedId private OrcamentoCategoriaId id;

  @MapsId("orcamentoId")
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ID_ORCAMENTO", nullable = false)
  private Orcamento orcamento;

  @MapsId("categoriaId")
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ID_CATEGORIA", nullable = false)
  private Categoria categoria;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ID_USUARIO", nullable = false)
  private Usuario usuario;
}
