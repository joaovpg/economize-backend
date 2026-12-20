package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.orcamento.OrcamentoRepository;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class ListarOrcamentos {
  private final UsuarioRepository usuarioRepository;
  private final OrcamentoRepository orcamentoRepository;
  private final ApurarConsumoOrcamento apurarConsumo;

  public ListarOrcamentos(
      UsuarioRepository usuarioRepository,
      OrcamentoRepository orcamentoRepository,
      ApurarConsumoOrcamento apurarConsumo) {
    this.usuarioRepository = usuarioRepository;
    this.orcamentoRepository = orcamentoRepository;
    this.apurarConsumo = apurarConsumo;
  }

  /**
   * Orcamentos do Usuario com o Periodo de referencia do mes informado. Valor nulo assume o mes
   * atual no fuso do Usuario.
   */
  @Transactional
  public List<OrcamentoResultado> executar(UUID usuarioId, YearMonth mes) {
    var usuario =
        usuarioRepository
            .buscarAtivo(usuarioId)
            .orElseThrow(OrcamentoValidacao::usuarioNaoEncontrado);
    var mesReferencia =
        mes != null ? mes : YearMonth.from(LocalDate.now(ZoneId.of(usuario.getTimezone())));
    var orcamentos = orcamentoRepository.listarDoUsuario(usuarioId);
    var periodosReferencia =
        apurarConsumo.periodosDeReferencia(usuarioId, orcamentos, mesReferencia.atDay(1));
    return orcamentos.stream()
        .map(
            orcamento ->
                OrcamentoResultado.de(orcamento, periodosReferencia.get(orcamento.getId())))
        .toList();
  }
}
