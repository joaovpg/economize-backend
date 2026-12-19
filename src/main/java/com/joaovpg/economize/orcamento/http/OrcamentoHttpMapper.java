package com.joaovpg.economize.orcamento.http;

import com.joaovpg.economize.orcamento.application.CadastrarOrcamento;
import com.joaovpg.economize.orcamento.application.EditarOrcamento;
import com.joaovpg.economize.orcamento.application.OrcamentoResultado;
import com.joaovpg.economize.orcamento.http.dto.request.CadastrarOrcamentoRequest;
import com.joaovpg.economize.orcamento.http.dto.request.EditarOrcamentoRequest;
import com.joaovpg.economize.orcamento.http.dto.response.CategoriaOrcamentoResponse;
import com.joaovpg.economize.orcamento.http.dto.response.OrcamentoResponse;
import com.joaovpg.economize.orcamento.http.dto.response.PeriodoOrcamentoResponse;
import java.time.YearMonth;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.CDI)
interface OrcamentoHttpMapper {
  CadastrarOrcamento.Comando toCommand(UUID usuarioId, CadastrarOrcamentoRequest request);

  EditarOrcamento.Comando toCommand(
      UUID usuarioId, UUID orcamentoId, EditarOrcamentoRequest request);

  OrcamentoResponse toResponse(OrcamentoResultado resultado);

  CategoriaOrcamentoResponse toResponse(OrcamentoResultado.CategoriaResultado categoria);

  PeriodoOrcamentoResponse toResponse(OrcamentoResultado.PeriodoResultado periodo);

  /** O formato yyyy-MM ja foi validado pelo contrato HTTP antes desta conversao. */
  default YearMonth toYearMonth(String mesInicial) {
    return YearMonth.parse(mesInicial);
  }
}
