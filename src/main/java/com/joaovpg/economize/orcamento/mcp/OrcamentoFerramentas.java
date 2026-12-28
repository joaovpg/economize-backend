package com.joaovpg.economize.orcamento.mcp;

import com.joaovpg.economize.orcamento.application.ConsultarPeriodosOrcamento;
import com.joaovpg.economize.orcamento.application.ListarOrcamentos;
import com.joaovpg.economize.orcamento.application.OrcamentoResultado;
import com.joaovpg.economize.orcamento.mcp.dto.ListagemOrcamentosResposta;
import com.joaovpg.economize.orcamento.mcp.dto.ListagemOrcamentosResposta.CategoriaOrcamentoResposta;
import com.joaovpg.economize.orcamento.mcp.dto.ListagemOrcamentosResposta.OrcamentoResposta;
import com.joaovpg.economize.orcamento.mcp.dto.PeriodoOrcamentoResposta;
import com.joaovpg.economize.orcamento.mcp.dto.PeriodosOrcamentoResposta;
import com.joaovpg.economize.shared.mcp.FerramentaMcp;
import com.joaovpg.economize.shared.mcp.ParametrosMcp;
import com.joaovpg.economize.shared.mcp.RecusarArgumentosDesconhecidos;
import com.joaovpg.economize.shared.mcp.SegurancaMcp;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import io.quarkiverse.mcp.server.ToolGuardrails;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.common.annotation.Blocking;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.faulttolerance.Timeout;

@ApplicationScoped
@FerramentaMcp
@Blocking
@Timeout
@RolesAllowed(SegurancaMcp.ESCOPO_LEITURA)
public class OrcamentoFerramentas {
  private final ListarOrcamentos listarOrcamentos;
  private final ConsultarPeriodosOrcamento consultarPeriodos;
  private final SecurityIdentity identidade;

  public OrcamentoFerramentas(
      ListarOrcamentos listarOrcamentos,
      ConsultarPeriodosOrcamento consultarPeriodos,
      SecurityIdentity identidade) {
    this.listarOrcamentos = listarOrcamentos;
    this.consultarPeriodos = consultarPeriodos;
    this.identidade = identidade;
  }

  @ToolGuardrails(input = RecusarArgumentosDesconhecidos.class)
  @Tool(
      name = "listar_orcamentos",
      description =
          "Lista os orcamentos do Usuario com limite, categorias e o periodo de referencia do mes,"
              + " com realizado, planejado, consumido e disponivel. Use para perguntas sobre metas"
              + " de gasto e sobre quanto ainda cabe em um orcamento. Receitas e transferencias nao"
              + " entram no consumo.",
      annotations =
          @Tool.Annotations(
              readOnlyHint = true,
              destructiveHint = false,
              idempotentHint = true,
              openWorldHint = false))
  public ListagemOrcamentosResposta listar(
      @ToolArg(
              name = "mes",
              description = "Mes de referencia no formato AAAA-MM. Omitido: mes atual.",
              required = false)
          String mes) {
    var resultados =
        listarOrcamentos.executar(
            SegurancaMcp.usuarioId(identidade), ParametrosMcp.mes("mes", mes));
    return new ListagemOrcamentosResposta(
        resultados.stream().map(OrcamentoFerramentas::orcamento).toList());
  }

  @ToolGuardrails(input = RecusarArgumentosDesconhecidos.class)
  @Tool(
      name = "consultar_periodos_orcamento",
      description =
          "Mostra o historico de periodos de um orcamento, do mais antigo ao mais recente, com o"
              + " consumo de cada um. Use para comparar meses ou periodos de um mesmo orcamento. O"
              + " historico usa a definicao atual do orcamento.",
      annotations =
          @Tool.Annotations(
              readOnlyHint = true,
              destructiveHint = false,
              idempotentHint = true,
              openWorldHint = false))
  public PeriodosOrcamentoResposta periodos(
      @ToolArg(
              name = "orcamentoId",
              description = "Identificador do orcamento, obtido em listar_orcamentos.")
          String orcamentoId,
      @ToolArg(
              name = "ate",
              description = "Mes final do historico no formato AAAA-MM. Omitido: mes atual.",
              required = false)
          String ate,
      @ToolArg(
              name = "quantidade",
              description = "Quantidade de periodos, de 1 a 12. Omitido: 6.",
              required = false)
          Integer quantidade) {
    var periodos =
        consultarPeriodos.executar(
            SegurancaMcp.usuarioId(identidade),
            ParametrosMcp.uuid("orcamentoId", orcamentoId),
            ParametrosMcp.mes("ate", ate),
            quantidade);
    return new PeriodosOrcamentoResposta(
        periodos.stream().map(OrcamentoFerramentas::periodo).toList());
  }

  private static OrcamentoResposta orcamento(OrcamentoResultado orcamento) {
    return new OrcamentoResposta(
        orcamento.id(),
        orcamento.nome(),
        orcamento.valorLimite(),
        orcamento.mesesPorPeriodo(),
        orcamento.mesInicial().toString(),
        orcamento.categorias().stream()
            .map(
                categoria ->
                    new CategoriaOrcamentoResposta(
                        categoria.id(), categoria.nome(), categoria.ativo()))
            .toList(),
        periodo(orcamento.periodoReferencia()));
  }

  private static PeriodoOrcamentoResposta periodo(OrcamentoResultado.PeriodoResultado periodo) {
    return new PeriodoOrcamentoResposta(
        periodo.mesInicial().toString(),
        periodo.mesFinal().toString(),
        periodo.valorLimite(),
        periodo.realizado(),
        periodo.planejado(),
        periodo.consumido(),
        periodo.disponivel(),
        periodo.excedido());
  }
}
