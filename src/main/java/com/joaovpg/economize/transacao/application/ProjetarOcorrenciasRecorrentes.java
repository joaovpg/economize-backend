package com.joaovpg.economize.transacao.application;

import com.joaovpg.economize.categoria.domain.FiltroCategoria;
import com.joaovpg.economize.recorrencia.SegmentoRecorrencia;
import com.joaovpg.economize.recorrencia.SegmentoRecorrenciaRepository;
import com.joaovpg.economize.recorrencia.SupressaoRecorrencia;
import com.joaovpg.economize.recorrencia.SupressaoRecorrenciaRepository;
import com.joaovpg.economize.transacao.Transacao;
import com.joaovpg.economize.transacao.TransacaoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Lê os Segmentos e as ocorrências materializadas de um intervalo e os resolve pelas regras de
 * {@link ResolverOcorrenciasRecorrentes}. É o caminho único de projeção de recorrências, usado pela
 * consulta de Transações e pela apuração de consumo dos Orçamentos.
 */
@ApplicationScoped
public class ProjetarOcorrenciasRecorrentes {
  private final TransacaoRepository transacaoRepository;
  private final SegmentoRecorrenciaRepository segmentoRepository;
  private final SupressaoRecorrenciaRepository supressaoRepository;
  private final ResolverOcorrenciasRecorrentes resolverOcorrencias;

  public ProjetarOcorrenciasRecorrentes(
      TransacaoRepository transacaoRepository,
      SegmentoRecorrenciaRepository segmentoRepository,
      SupressaoRecorrenciaRepository supressaoRepository,
      ResolverOcorrenciasRecorrentes resolverOcorrencias) {
    this.transacaoRepository = transacaoRepository;
    this.segmentoRepository = segmentoRepository;
    this.supressaoRepository = supressaoRepository;
    this.resolverOcorrencias = resolverOcorrencias;
  }

  /** Ocorrências com Data financeira entre {@code inicio} e {@code fim}, inclusive. */
  public List<ResolverOcorrenciasRecorrentes.Resultado> noPeriodo(
      UUID usuarioId,
      LocalDate inicio,
      LocalDate fim,
      Set<UUID> contaIds,
      FiltroCategoria filtroCategoria) {
    var segmentos =
        segmentoRepository.consultarProjetaveis(usuarioId, inicio, fim, contaIds, filtroCategoria);
    var porDataFinanceira =
        transacaoRepository.consultarRecorrentes(usuarioId, inicio, fim, contaIds, filtroCategoria);
    return projetar(
        usuarioId, segmentos, porDataFinanceira, inicio, fim, contaIds, filtroCategoria);
  }

  /** Ocorrências de qualquer Categoria com Data financeira até {@code fim}, sem limite inferior. */
  public List<ResolverOcorrenciasRecorrentes.Resultado> ate(
      UUID usuarioId, LocalDate fim, Set<UUID> contaIds) {
    var segmentos = segmentoRepository.consultarProjetaveisAte(usuarioId, fim, contaIds);
    var porDataFinanceira = transacaoRepository.consultarRecorrentesAte(usuarioId, fim, contaIds);
    return projetar(
        usuarioId,
        segmentos,
        porDataFinanceira,
        null,
        fim,
        contaIds,
        FiltroCategoria.semRestricao());
  }

  /** Resolve as ocorrências a partir dos Segmentos e das Transações já lidos pelos chamadores. */
  private List<ResolverOcorrenciasRecorrentes.Resultado> projetar(
      UUID usuarioId,
      List<SegmentoRecorrencia> segmentos,
      List<Transacao> porDataFinanceira,
      LocalDate inicio,
      LocalDate fim,
      Set<UUID> contaIds,
      FiltroCategoria filtroCategoria) {
    var transacoes =
        unirTransacoesRecorrentes(
            porDataFinanceira,
            transacaoRepository.consultarRecorrentesDosSegmentos(
                usuarioId, idsSegmentos(segmentos)));
    return resolverOcorrencias
        .resolver(segmentos, transacoes, supressoes(segmentos, usuarioId), inicio, fim)
        .stream()
        .filter(resultado -> atendeFiltros(resultado, contaIds, filtroCategoria))
        .toList();
  }

  private List<SupressaoRecorrencia> supressoes(
      List<SegmentoRecorrencia> segmentos, UUID usuarioId) {
    return supressaoRepository.listarDoUsuarioNosSegmentos(usuarioId, idsSegmentos(segmentos));
  }

  private Set<UUID> idsSegmentos(List<SegmentoRecorrencia> segmentos) {
    return segmentos.stream().map(SegmentoRecorrencia::getId).collect(Collectors.toSet());
  }

  private List<Transacao> unirTransacoesRecorrentes(
      List<Transacao> porDataFinanceira, List<Transacao> porSegmento) {
    var ids = new LinkedHashSet<UUID>();
    var resultado = new ArrayList<Transacao>();
    for (var transacao : porDataFinanceira) {
      if (ids.add(transacao.getId())) {
        resultado.add(transacao);
      }
    }
    for (var transacao : porSegmento) {
      if (ids.add(transacao.getId())) {
        resultado.add(transacao);
      }
    }
    return resultado;
  }

  private boolean atendeFiltros(
      ResolverOcorrenciasRecorrentes.Resultado resultado,
      Set<UUID> contaIds,
      FiltroCategoria filtroCategoria) {
    return (contaIds.isEmpty() || contaIds.contains(resultado.contaId()))
        && filtroCategoria.aceita(resultado.categoriaId());
  }
}
