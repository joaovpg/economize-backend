package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.orcamento.OrcamentoRepository;
import com.joaovpg.economize.orcamento.domain.PeriodoOrcamento;
import com.joaovpg.economize.usuario.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Historico de Periodos de um Orcamento, sempre calculado com a definicao atual (ADR 0016). O
 * consumo de todos os Periodos pedidos e apurado numa unica leitura.
 */
@ApplicationScoped
public class ConsultarPeriodosOrcamento {
  private final UsuarioRepository usuarioRepository;
  private final OrcamentoRepository orcamentoRepository;
  private final ApurarConsumoOrcamento apurarConsumo;

  public ConsultarPeriodosOrcamento(
      UsuarioRepository usuarioRepository,
      OrcamentoRepository orcamentoRepository,
      ApurarConsumoOrcamento apurarConsumo) {
    this.usuarioRepository = usuarioRepository;
    this.orcamentoRepository = orcamentoRepository;
    this.apurarConsumo = apurarConsumo;
  }

  /**
   * Periodo que contem {@code ate} e os anteriores, em ordem cronologica. Valores nulos assumem o
   * mes atual no fuso do Usuario e {@value PeriodoOrcamento#QUANTIDADE_PERIODOS_PADRAO} periodos.
   */
  @Transactional
  public List<OrcamentoResultado.PeriodoResultado> executar(
      UUID usuarioId, UUID orcamentoId, YearMonth ate, Integer quantidade) {
    var quantidadePeriodos = OrcamentoValidacao.quantidadePeriodos(quantidade);
    var usuario =
        usuarioRepository
            .buscarAtivo(usuarioId)
            .orElseThrow(OrcamentoValidacao::usuarioNaoEncontrado);
    var orcamento =
        orcamentoRepository
            .buscarDoUsuario(orcamentoId, usuarioId)
            .orElseThrow(OrcamentoValidacao::orcamentoNaoEncontrado);
    var mesAte =
        ate != null ? ate : YearMonth.from(LocalDate.now(ZoneId.of(usuario.getTimezone())));
    var periodos =
        PeriodoOrcamento.historico(
            YearMonth.from(orcamento.getMesInicial()),
            orcamento.getMesesPorPeriodo(),
            mesAte,
            quantidadePeriodos);
    if (periodos.isEmpty()) {
      return List.of();
    }

    var consumos =
        apurarConsumo
            .apurar(usuarioId, List.of(new ApurarConsumoOrcamento.Pedido(orcamento, periodos)))
            .get(orcamentoId);
    return periodos.stream()
        .map(
            periodo ->
                OrcamentoResultado.PeriodoResultado.de(
                    periodo, orcamento.getValorLimite(), consumos.get(periodo)))
        .toList();
  }
}
