package com.joaovpg.economize.transacao.application;

import com.joaovpg.economize.shared.exception.RecursoNaoEncontradoException;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Periodo de uma consulta de Transacoes para o MCP, em que a ausencia de {@code inicio} e {@code
 * fim} significa o mes atual no fuso do Usuario.
 */
@ApplicationScoped
public class ResolverPeriodoConsulta {
  private final UsuarioRepository usuarioRepository;

  public ResolverPeriodoConsulta(UsuarioRepository usuarioRepository) {
    this.usuarioRepository = usuarioRepository;
  }

  @Transactional(Transactional.TxType.SUPPORTS)
  public Periodo executar(UUID usuarioId, YearMonth inicio, YearMonth fim) {
    if (inicio == null && fim == null) {
      var usuario =
          usuarioRepository
              .buscarAtivo(usuarioId)
              .orElseThrow(
                  () ->
                      new RecursoNaoEncontradoException(
                          "RECURSO_NAO_ENCONTRADO", "Recurso nao encontrado"));
      var mesAtual = YearMonth.from(LocalDate.now(ZoneId.of(usuario.getTimezone())));
      return new Periodo(mesAtual, mesAtual);
    }
    if (inicio == null || fim == null) {
      throw new ValidacaoException("periodo", "Inicio e fim devem ser informados juntos");
    }
    return new Periodo(inicio, fim);
  }

  public record Periodo(YearMonth inicio, YearMonth fim) {}
}
