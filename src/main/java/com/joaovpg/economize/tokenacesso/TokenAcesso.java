package com.joaovpg.economize.tokenacesso;

import com.joaovpg.economize.shared.persistence.EntidadeBase;
import com.joaovpg.economize.usuario.Usuario;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "TB011_TOKEN_ACESSO")
public class TokenAcesso extends EntidadeBase {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ID_USUARIO", nullable = false)
  private Usuario usuario;

  @Column(name = "STR_NOME", nullable = false, length = 120)
  private String nome;

  @Column(name = "STR_HASH", nullable = false, length = 64)
  private String hash;

  @Column(name = "STR_FINAL", nullable = false, length = 4)
  private String finalToken;

  @Column(name = "DHR_EXPIRACAO", nullable = false)
  private Instant expiraEm;

  @Column(name = "DHR_REVOGACAO")
  private Instant revogadoEm;

  @Column(name = "DHR_ULTIMO_USO")
  private Instant ultimoUsoEm;

  @ElementCollection(fetch = FetchType.LAZY)
  @CollectionTable(name = "TB012_TOKEN_ACESSO_ESCOPO", joinColumns = @JoinColumn(name = "ID_TOKEN"))
  @Column(name = "STR_ESCOPO", nullable = false, length = 40)
  private Set<String> escopos = new HashSet<>();
}
