package com.joaovpg.economize.orcamento;

import com.joaovpg.economize.shared.persistence.EntidadeBase;
import com.joaovpg.economize.usuario.Usuario;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "TB009_ORCAMENTO")
public class Orcamento extends EntidadeBase {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ID_USUARIO", nullable = false)
  private Usuario usuario;

  @Column(name = "STR_NOME", nullable = false, length = 120)
  private String nome;

  @Column(name = "DEC_VALOR_LIMITE", nullable = false, precision = 19, scale = 4)
  private BigDecimal valorLimite;

  @Column(name = "INT_MESES_PERIODO", nullable = false)
  private int mesesPorPeriodo;

  @Column(name = "DAT_MES_INICIAL", nullable = false)
  private LocalDate mesInicial;

  @OneToMany(mappedBy = "orcamento", cascade = CascadeType.ALL, orphanRemoval = true)
  private Set<OrcamentoCategoria> categorias = new HashSet<>();
}
