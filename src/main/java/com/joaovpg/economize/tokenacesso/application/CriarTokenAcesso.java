package com.joaovpg.economize.tokenacesso.application;

import com.joaovpg.economize.shared.exception.RegraNegocioException;
import com.joaovpg.economize.tokenacesso.TokenAcesso;
import com.joaovpg.economize.tokenacesso.TokenAcessoRepository;
import com.joaovpg.economize.tokenacesso.domain.EscopoTokenAcesso;
import com.joaovpg.economize.tokenacesso.domain.SegredoTokenAcesso;
import com.joaovpg.economize.usuario.UsuarioRepository;
import com.joaovpg.economize.usuario.application.VerificacaoSenha;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
public class CriarTokenAcesso {
  static final int LIMITE_TOKENS_ATIVOS = 10;

  private final UsuarioRepository usuarioRepository;
  private final VerificacaoSenha verificacaoSenha;
  private final TokenAcessoRepository tokenAcessoRepository;

  public CriarTokenAcesso(
      UsuarioRepository usuarioRepository,
      VerificacaoSenha verificacaoSenha,
      TokenAcessoRepository tokenAcessoRepository) {
    this.usuarioRepository = usuarioRepository;
    this.verificacaoSenha = verificacaoSenha;
    this.tokenAcessoRepository = tokenAcessoRepository;
  }

  /**
   * Cria o token e devolve o segredo uma unica vez. O Usuario fica bloqueado para escrita antes da
   * contagem, para que criacoes simultaneas nao ultrapassem o limite de tokens ativos.
   */
  @Transactional
  public Resultado executar(Comando comando) {
    var nome = TokenAcessoValidacao.nome(comando.nome());
    var dias = TokenAcessoValidacao.diasValidade(comando.diasValidade());
    var escopos = TokenAcessoValidacao.escopos(comando.escopos());
    var agora = Instant.now();

    var usuario =
        usuarioRepository
            .buscarAtivoParaEscrita(comando.usuarioId())
            .orElseThrow(TokenAcessoValidacao::usuarioNaoEncontrado);
    if (!verificacaoSenha.conferir(Optional.of(usuario.getSenhaHash()), comando.senha())) {
      throw new RegraNegocioException("SENHA_INCORRETA", "Senha incorreta");
    }
    if (tokenAcessoRepository.contarAtivosDoUsuario(usuario.getId(), agora)
        >= LIMITE_TOKENS_ATIVOS) {
      throw new RegraNegocioException(
          "LIMITE_TOKENS_ATIVOS",
          "Limite de %d tokens de acesso ativos atingido".formatted(LIMITE_TOKENS_ATIVOS));
    }

    var segredo = SegredoTokenAcesso.gerar();
    var token = new TokenAcesso();
    token.setUsuario(usuario);
    token.setNome(nome);
    token.setHash(segredo.hash());
    token.setFinalToken(segredo.finalToken());
    token.setExpiraEm(agora.plus(Duration.ofDays(dias)));
    token.setEscopos(valores(escopos));
    tokenAcessoRepository.persist(token);

    return new Resultado(TokenAcessoResultado.de(token, agora), segredo.valor());
  }

  private static Set<String> valores(List<EscopoTokenAcesso> escopos) {
    return escopos.stream().map(EscopoTokenAcesso::valor).collect(Collectors.toSet());
  }

  public record Comando(
      UUID usuarioId, String nome, String senha, Integer diasValidade, List<String> escopos) {
    @Override
    public String toString() {
      return "Comando[usuarioId=%s, nome=%s, senha=***, diasValidade=%s, escopos=%s]"
          .formatted(usuarioId, nome, diasValidade, escopos);
    }
  }

  public record Resultado(TokenAcessoResultado token, String segredo) {
    @Override
    public String toString() {
      return "Resultado[token=" + token + ", segredo=***]";
    }
  }
}
