package com.joaovpg.economize.usuario.application;

import de.mkammerer.argon2.Argon2Factory;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class VerificacaoSenha {
  private static final String HASH_COMPARACAO =
      Argon2Factory.create().hash(2, 19_456, 1, "credencial-inexistente".toCharArray());

  /**
   * Confere a senha contra o hash do Usuario. Sem hash (Usuario inexistente ou inativo), executa a
   * mesma verificacao contra um hash falso e devolve falso, para que o tempo de resposta nao revele
   * se a conta existe.
   */
  public boolean conferir(Optional<String> senhaHash, String senha) {
    var argon2 = Argon2Factory.create();
    var senhaChars = senha.toCharArray();
    try {
      var senhaValida = argon2.verify(senhaHash.orElse(HASH_COMPARACAO), senhaChars);
      return senhaHash.isPresent() && senhaValida;
    } finally {
      argon2.wipeArray(senhaChars);
    }
  }
}
