package com.joaovpg.economize.orcamento.http;

import com.joaovpg.economize.orcamento.application.CadastrarOrcamento;
import com.joaovpg.economize.orcamento.application.ConsultarOrcamento;
import com.joaovpg.economize.orcamento.application.ConsultarPeriodosOrcamento;
import com.joaovpg.economize.orcamento.application.EditarOrcamento;
import com.joaovpg.economize.orcamento.application.ExcluirOrcamento;
import com.joaovpg.economize.orcamento.application.ListarOrcamentos;
import com.joaovpg.economize.orcamento.http.dto.request.CadastrarOrcamentoRequest;
import com.joaovpg.economize.orcamento.http.dto.request.EditarOrcamentoRequest;
import com.joaovpg.economize.orcamento.http.dto.response.OrcamentoResponse;
import com.joaovpg.economize.orcamento.http.dto.response.PeriodoOrcamentoResponse;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import com.joaovpg.economize.shared.http.erro.LogHttpErrors;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.resteasy.reactive.RestResponse;

@LogHttpErrors
public class OrcamentoResource implements OrcamentoResourceApi {
  private final CadastrarOrcamento cadastrarOrcamento;
  private final ListarOrcamentos listarOrcamentos;
  private final ConsultarOrcamento consultarOrcamento;
  private final EditarOrcamento editarOrcamento;
  private final ExcluirOrcamento excluirOrcamento;
  private final ConsultarPeriodosOrcamento consultarPeriodosOrcamento;
  private final OrcamentoHttpMapper mapper;
  private final JsonWebToken token;

  OrcamentoResource(
      CadastrarOrcamento cadastrarOrcamento,
      ListarOrcamentos listarOrcamentos,
      ConsultarOrcamento consultarOrcamento,
      EditarOrcamento editarOrcamento,
      ExcluirOrcamento excluirOrcamento,
      ConsultarPeriodosOrcamento consultarPeriodosOrcamento,
      OrcamentoHttpMapper mapper,
      JsonWebToken token) {
    this.cadastrarOrcamento = cadastrarOrcamento;
    this.listarOrcamentos = listarOrcamentos;
    this.consultarOrcamento = consultarOrcamento;
    this.editarOrcamento = editarOrcamento;
    this.excluirOrcamento = excluirOrcamento;
    this.consultarPeriodosOrcamento = consultarPeriodosOrcamento;
    this.mapper = mapper;
    this.token = token;
  }

  @Override
  @Timeout
  public RestResponse<OrcamentoResponse> cadastrar(CadastrarOrcamentoRequest request) {
    var resultado = cadastrarOrcamento.executar(mapper.toCommand(usuarioId(), request));
    return RestResponse.status(RestResponse.Status.CREATED, mapper.toResponse(resultado));
  }

  @Override
  @Timeout
  public List<OrcamentoResponse> listar(String mes) {
    return listarOrcamentos.executar(usuarioId(), converterAnoMes("mes", mes)).stream()
        .map(mapper::toResponse)
        .toList();
  }

  @Override
  @Timeout
  public OrcamentoResponse consultar(UUID orcamentoId) {
    return mapper.toResponse(consultarOrcamento.executar(usuarioId(), orcamentoId));
  }

  @Override
  @Timeout
  public OrcamentoResponse editar(UUID orcamentoId, EditarOrcamentoRequest request) {
    var resultado = editarOrcamento.executar(mapper.toCommand(usuarioId(), orcamentoId, request));
    return mapper.toResponse(resultado);
  }

  @Override
  @Timeout
  public RestResponse<Void> excluir(UUID orcamentoId) {
    excluirOrcamento.executar(usuarioId(), orcamentoId);
    return RestResponse.noContent();
  }

  @Override
  @Timeout
  public List<PeriodoOrcamentoResponse> consultarPeriodos(
      UUID orcamentoId, String ate, String quantidade) {
    var periodos =
        consultarPeriodosOrcamento.executar(
            usuarioId(), orcamentoId, converterAnoMes("ate", ate), converterQuantidade(quantidade));
    return periodos.stream().map(mapper::toResponse).toList();
  }

  private UUID usuarioId() {
    return UUID.fromString(token.getSubject());
  }

  private static YearMonth converterAnoMes(String parametro, String valor) {
    if (valor == null) {
      return null;
    }
    if (!valor.matches(FormatoAnoMes.REGEX)) {
      throw new ValidacaoException(parametro, "Valor invalido");
    }
    return YearMonth.parse(valor);
  }

  private static Integer converterQuantidade(String quantidade) {
    if (quantidade == null) {
      return null;
    }
    try {
      return Integer.valueOf(quantidade);
    } catch (NumberFormatException exception) {
      throw new ValidacaoException("quantidade", "Valor invalido");
    }
  }
}
