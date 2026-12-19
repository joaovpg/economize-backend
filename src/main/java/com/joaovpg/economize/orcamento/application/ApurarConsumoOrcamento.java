package com.joaovpg.economize.orcamento.application;

import com.joaovpg.economize.categoria.CategoriaRepository;
import com.joaovpg.economize.orcamento.Orcamento;
import com.joaovpg.economize.orcamento.domain.ApuracaoConsumo;
import com.joaovpg.economize.orcamento.domain.ApuracaoConsumo.Consumo;
import com.joaovpg.economize.orcamento.domain.ApuracaoConsumo.Despesa;
import com.joaovpg.economize.orcamento.domain.ExpansaoCategorias;
import com.joaovpg.economize.orcamento.domain.PeriodoOrcamento;
import com.joaovpg.economize.transacao.TransacaoRepository;
import com.joaovpg.economize.transacao.application.ProjetarOcorrenciasRecorrentes;
import com.joaovpg.economize.transacao.domain.TipoTransacao;
import com.joaovpg.economize.usuario.Usuario;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Apura o consumo dos periodos de um ou mais Orcamentos (ADR 0016). As Transacoes do intervalo que
 * cobre todos os periodos pedidos sao lidas uma unica vez; cada periodo e separado em memoria.
 */
@ApplicationScoped
public class ApurarConsumoOrcamento {
  private final CategoriaRepository categoriaRepository;
  private final TransacaoRepository transacaoRepository;
  private final ProjetarOcorrenciasRecorrentes projetarOcorrencias;

  public ApurarConsumoOrcamento(
      CategoriaRepository categoriaRepository,
      TransacaoRepository transacaoRepository,
      ProjetarOcorrenciasRecorrentes projetarOcorrencias) {
    this.categoriaRepository = categoriaRepository;
    this.transacaoRepository = transacaoRepository;
    this.projetarOcorrencias = projetarOcorrencias;
  }

  /** Consumo de cada periodo pedido, indexado por Orcamento e depois por Periodo. */
  @Transactional(Transactional.TxType.SUPPORTS)
  public Map<UUID, Map<PeriodoOrcamento, Consumo>> apurar(UUID usuarioId, List<Pedido> pedidos) {
    var resultado = new HashMap<UUID, Map<PeriodoOrcamento, Consumo>>();
    var periodos = pedidos.stream().flatMap(pedido -> pedido.periodos().stream()).toList();
    if (periodos.isEmpty()) {
      pedidos.forEach(pedido -> resultado.put(pedido.orcamento().getId(), Map.of()));
      return resultado;
    }

    var paiPorCategoria = hierarquiaDoUsuario(usuarioId);
    var categoriasPorOrcamento = new HashMap<UUID, Set<UUID>>();
    var uniao = new HashSet<UUID>();
    for (var pedido : pedidos) {
      var selecionadas =
          pedido.orcamento().getCategorias().stream()
              .map(associacao -> associacao.getId().getCategoriaId())
              .toList();
      var expandidas = ExpansaoCategorias.expandir(paiPorCategoria, selecionadas);
      categoriasPorOrcamento.put(pedido.orcamento().getId(), expandidas);
      uniao.addAll(expandidas);
    }

    var inicio =
        periodos.stream().map(PeriodoOrcamento::mesInicial).min(YearMonth::compareTo).orElseThrow();
    var fim =
        periodos.stream().map(PeriodoOrcamento::mesFinal).max(YearMonth::compareTo).orElseThrow();
    var despesas = lerDespesas(usuarioId, inicio.atDay(1), fim.atEndOfMonth(), uniao);

    for (var pedido : pedidos) {
      var consumos = new LinkedHashMap<PeriodoOrcamento, Consumo>();
      var categorias = categoriasPorOrcamento.get(pedido.orcamento().getId());
      for (var periodo : pedido.periodos()) {
        consumos.put(periodo, ApuracaoConsumo.apurar(categorias, periodo, despesas));
      }
      resultado.put(pedido.orcamento().getId(), consumos);
    }
    return resultado;
  }

  /**
   * Orcamento com o Periodo de referencia e o consumo deste, calculado na data atual no fuso do
   * Usuario.
   */
  @Transactional(Transactional.TxType.SUPPORTS)
  public OrcamentoResultado resultadoDeReferencia(Usuario usuario, Orcamento orcamento) {
    var hoje = LocalDate.now(ZoneId.of(usuario.getTimezone()));
    var periodoReferencia =
        periodosDeReferencia(usuario.getId(), List.of(orcamento), hoje).get(orcamento.getId());
    return OrcamentoResultado.de(orcamento, periodoReferencia);
  }

  /** Periodo de referencia de cada Orcamento, com o consumo apurado numa unica leitura. */
  @Transactional(Transactional.TxType.SUPPORTS)
  public Map<UUID, OrcamentoResultado.PeriodoResultado> periodosDeReferencia(
      UUID usuarioId, Collection<Orcamento> orcamentos, LocalDate hoje) {
    var pedidos = new ArrayList<Pedido>();
    for (var orcamento : orcamentos) {
      var referencia =
          PeriodoOrcamento.referente(
              YearMonth.from(orcamento.getMesInicial()), orcamento.getMesesPorPeriodo(), hoje);
      pedidos.add(new Pedido(orcamento, List.of(referencia)));
    }
    var consumos = apurar(usuarioId, pedidos);

    var resultado = new HashMap<UUID, OrcamentoResultado.PeriodoResultado>();
    for (var pedido : pedidos) {
      var periodo = pedido.periodos().getFirst();
      var consumo = consumos.get(pedido.orcamento().getId()).get(periodo);
      resultado.put(
          pedido.orcamento().getId(),
          OrcamentoResultado.PeriodoResultado.de(
              periodo, pedido.orcamento().getValorLimite(), consumo));
    }
    return resultado;
  }

  /**
   * Despesas das Categorias informadas no intervalo, vindas das Transacoes simples e das
   * ocorrencias recorrentes (materializadas ou virtuais) resolvidas pelo mesmo caminho da consulta.
   */
  private List<Despesa> lerDespesas(
      UUID usuarioId, LocalDate inicio, LocalDate fim, Set<UUID> categoriaIds) {
    var simples =
        transacaoRepository
            .consultarSimples(usuarioId, inicio, fim, Set.of(), categoriaIds)
            .stream()
            .filter(transacao -> transacao.getTipo() == TipoTransacao.DESPESA)
            .filter(transacao -> transacao.getCategoria() != null)
            .map(
                transacao ->
                    new Despesa(
                        transacao.getCategoria().getId(),
                        transacao.getDataFinanceira(),
                        transacao.getSituacao(),
                        transacao.getValor()));
    var recorrentes =
        projetarOcorrencias.noPeriodo(usuarioId, inicio, fim, Set.of(), categoriaIds).stream()
            .filter(resultado -> resultado.tipo() == TipoTransacao.DESPESA)
            .map(
                resultado ->
                    new Despesa(
                        resultado.categoriaId(),
                        resultado.dataFinanceira(),
                        resultado.situacao(),
                        resultado.valor().negate()));
    return Stream.concat(simples, recorrentes).toList();
  }

  /** Hierarquia atual de todas as Categorias do Usuario, inclusive inativas: categoria -> pai. */
  private Map<UUID, UUID> hierarquiaDoUsuario(UUID usuarioId) {
    var paiPorCategoria = new HashMap<UUID, UUID>();
    for (var categoria : categoriaRepository.listarDoUsuario(usuarioId, null)) {
      paiPorCategoria.put(
          categoria.getId(),
          categoria.getCategoriaPai() == null ? null : categoria.getCategoriaPai().getId());
    }
    return paiPorCategoria;
  }

  /** Pedido de apuracao: um Orcamento e os periodos cujo consumo se deseja. */
  public record Pedido(Orcamento orcamento, List<PeriodoOrcamento> periodos) {}
}
