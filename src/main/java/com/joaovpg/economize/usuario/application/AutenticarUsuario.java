package com.joaovpg.economize.usuario.application;

import com.joaovpg.economize.shared.exception.AutenticacaoException;
import com.joaovpg.economize.usuario.Usuario;
import com.joaovpg.economize.usuario.UsuarioRepository;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;

@ApplicationScoped
public class AutenticarUsuario {
  private final UsuarioRepository usuarioRepository;
  private final VerificacaoSenha verificacaoSenha;

  public AutenticarUsuario(UsuarioRepository usuarioRepository, VerificacaoSenha verificacaoSenha) {
    this.usuarioRepository = usuarioRepository;
    this.verificacaoSenha = verificacaoSenha;
  }

  public Resultado executar(Comando comando) {
    var usuario = usuarioRepository.buscarPorEmail(comando.email()).filter(Usuario::isAtivo);
    if (!verificacaoSenha.conferir(usuario.map(Usuario::getSenhaHash), comando.senha())) {
      throw new AutenticacaoException("CREDENCIAIS_INVALIDAS", "E-mail ou senha invalidos");
    }
    var token =
        Jwt.subject(usuario.orElseThrow().getId().toString()).groups(Set.of("usuario")).sign();
    return new Resultado(token);
  }

  public record Comando(String email, String senha) {}

  public record Resultado(String token) {}
}
