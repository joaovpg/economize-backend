package com.joaovpg.economize.transacao.application;

import com.joaovpg.economize.conta.ContaFinanceiraRepository;
import com.joaovpg.economize.shared.exception.RecursoNaoEncontradoException;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Saldo de cada Conta financeira ao fim de uma data, incluindo as transacoes planejadas dessa data.
 */
@ApplicationScoped
public class ConsultarSaldos {
  private static final int MESES_A_FRENTE = 12;

  private final UsuarioRepository usuarioRepository;
  private final ContaFinanceiraRepository contaRepository;
  private final ApurarSaldosConta apurarSaldos;

  public ConsultarSaldos(
      UsuarioRepository usuarioRepository,
      ContaFinanceiraRepository contaRepository,
      ApurarSaldosConta apurarSaldos) {
    this.usuarioRepository = usuarioRepository;
    this.contaRepository = contaRepository;
    this.apurarSaldos = apurarSaldos;
  }

  /** Data nula assume hoje no fuso do Usuario. */
  @Transactional(Transactional.TxType.SUPPORTS)
  public Resultado executar(UUID usuarioId, LocalDate data) {
    var usuario =
        usuarioRepository
            .buscarAtivo(usuarioId)
            .orElseThrow(
                () ->
                    new RecursoNaoEncontradoException(
                        "RECURSO_NAO_ENCONTRADO", "Recurso nao encontrado"));
    var hoje = LocalDate.now(ZoneId.of(usuario.getTimezone()));
    var dataConsulta = data == null ? hoje : data;
    if (dataConsulta.isAfter(hoje.plusMonths(MESES_A_FRENTE))) {
      throw new ValidacaoException("data", "A data deve ter no maximo 12 meses a frente de hoje");
    }

    var contas = contaRepository.listarDoUsuario(usuarioId);
    var saldos = apurarSaldos.ate(usuarioId, contas, Set.of(), dataConsulta);
    var saldoPorConta =
        saldos.stream()
            .collect(
                Collectors.toMap(SaldoAberturaConta::contaId, SaldoAberturaConta::saldoAbertura));
    var linhas =
        contas.stream()
            .map(
                conta ->
                    new SaldoConta(
                        conta.getId(),
                        conta.getNome(),
                        conta.isAtivo(),
                        saldoPorConta.get(conta.getId())))
            .toList();
    return new Resultado(dataConsulta, linhas, apurarSaldos.total(saldos));
  }

  public record Resultado(LocalDate data, List<SaldoConta> contas, BigDecimal total) {}

  public record SaldoConta(UUID contaId, String nome, boolean ativo, BigDecimal saldo) {}
}
