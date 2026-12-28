package com.joaovpg.economize.transacao.mcp;

import com.joaovpg.economize.categoria.Categoria;
import com.joaovpg.economize.categoria.application.ListarCategorias;
import com.joaovpg.economize.conta.application.ContaResultado;
import com.joaovpg.economize.conta.application.ListarContas;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import com.joaovpg.economize.shared.mcp.FerramentaMcp;
import com.joaovpg.economize.shared.mcp.ParametrosMcp;
import com.joaovpg.economize.shared.mcp.RecusarArgumentosDesconhecidos;
import com.joaovpg.economize.shared.mcp.SegurancaMcp;
import com.joaovpg.economize.transacao.application.ConsultarSaldos;
import com.joaovpg.economize.transacao.application.ConsultarTransacoes;
import com.joaovpg.economize.transacao.application.ResolverPeriodoConsulta;
import com.joaovpg.economize.transacao.application.ResumirTransacoes;
import com.joaovpg.economize.transacao.mcp.dto.ExtratoResposta;
import com.joaovpg.economize.transacao.mcp.dto.ExtratoResposta.ItemResposta;
import com.joaovpg.economize.transacao.mcp.dto.PeriodoResposta;
import com.joaovpg.economize.transacao.mcp.dto.ReferenciaResposta;
import com.joaovpg.economize.transacao.mcp.dto.ResumoResposta;
import com.joaovpg.economize.transacao.mcp.dto.ResumoResposta.CategoriaResumoResposta;
import com.joaovpg.economize.transacao.mcp.dto.ResumoResposta.TotaisCategoriaMesResposta;
import com.joaovpg.economize.transacao.mcp.dto.ResumoResposta.TotaisCategoriaResposta;
import com.joaovpg.economize.transacao.mcp.dto.ResumoResposta.TotaisMesResposta;
import com.joaovpg.economize.transacao.mcp.dto.ResumoResposta.TotaisResposta;
import com.joaovpg.economize.transacao.mcp.dto.ResumoResposta.ValoresResposta;
import com.joaovpg.economize.transacao.mcp.dto.SaldosResposta;
import com.joaovpg.economize.transacao.mcp.dto.SaldosResposta.SaldoContaResposta;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolArg;
import io.quarkiverse.mcp.server.ToolGuardrails;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.common.annotation.Blocking;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.eclipse.microprofile.faulttolerance.Timeout;

@ApplicationScoped
@FerramentaMcp
@Blocking
@Timeout
@RolesAllowed(SegurancaMcp.ESCOPO_LEITURA)
public class TransacaoFerramentas {
  static final int TAMANHO_PAGINA = 100;
  private static final String SEM_CATEGORIA = "Sem categoria";

  private final ConsultarSaldos consultarSaldos;
  private final ResolverPeriodoConsulta resolverPeriodo;
  private final ConsultarTransacoes consultarTransacoes;
  private final ResumirTransacoes resumirTransacoes;
  private final ListarContas listarContas;
  private final ListarCategorias listarCategorias;
  private final SecurityIdentity identidade;

  public TransacaoFerramentas(
      ConsultarSaldos consultarSaldos,
      ResolverPeriodoConsulta resolverPeriodo,
      ConsultarTransacoes consultarTransacoes,
      ResumirTransacoes resumirTransacoes,
      ListarContas listarContas,
      ListarCategorias listarCategorias,
      SecurityIdentity identidade) {
    this.consultarSaldos = consultarSaldos;
    this.resolverPeriodo = resolverPeriodo;
    this.consultarTransacoes = consultarTransacoes;
    this.resumirTransacoes = resumirTransacoes;
    this.listarContas = listarContas;
    this.listarCategorias = listarCategorias;
    this.identidade = identidade;
  }

  @ToolGuardrails(input = RecusarArgumentosDesconhecidos.class)
  @Tool(
      name = "consultar_saldos",
      description =
          "Retorna o saldo de cada conta ao fim de uma data e o total das contas. Use para"
              + " perguntas como 'quanto tenho hoje?' ou 'quanto eu tinha no fim de marco?'. Inclui"
              + " as transacoes planejadas e as ocorrencias recorrentes previstas ate a data. Para"
              + " o fim de um mes, o saldo e o mesmo do inicio do mes seguinte.",
      annotations =
          @Tool.Annotations(
              readOnlyHint = true,
              destructiveHint = false,
              idempotentHint = true,
              openWorldHint = false))
  public SaldosResposta saldos(
      @ToolArg(
              name = "data",
              description =
                  "Data no formato AAAA-MM-DD, de ate 12 meses a frente. Omitido: hoje, no fuso do"
                      + " Usuario.",
              required = false)
          String data) {
    var usuarioId = SegurancaMcp.usuarioId(identidade);
    var resultado = consultarSaldos.executar(usuarioId, ParametrosMcp.data("data", data));
    return new SaldosResposta(
        resultado.data().toString(),
        resultado.contas().stream()
            .map(
                conta ->
                    new SaldoContaResposta(
                        conta.contaId(), conta.nome(), conta.ativo(), conta.saldo()))
            .toList(),
        resultado.total());
  }

  @ToolGuardrails(input = RecusarArgumentosDesconhecidos.class)
  @Tool(
      name = "consultar_transacoes",
      description =
          "Lista, em paginas de 100 itens, o extrato de um periodo, com valor assinado (saidas"
              + " negativas), situacao, conta, categoria e parcela quando houver. Use para ver"
              + " transacoes especificas, como 'o que paguei de luz em julho?'. Para totais,"
              + " prefira resumir_transacoes. O campo origem identifica TRANSFERENCIA e"
              + " SALDO_INICIAL_CONTA, que nao sao receita nem gasto e por isso nao trazem tipo.",
      annotations =
          @Tool.Annotations(
              readOnlyHint = true,
              destructiveHint = false,
              idempotentHint = true,
              openWorldHint = false))
  public ExtratoResposta extrato(
      @ToolArg(
              name = "inicio",
              description =
                  "Primeiro mes do periodo, no formato AAAA-MM. Informe junto com fim. Omitidos os"
                      + " dois: mes atual.",
              required = false)
          String inicio,
      @ToolArg(
              name = "fim",
              description =
                  "Ultimo mes do periodo, no formato AAAA-MM. Juntos, o periodo tem no maximo 12"
                      + " meses.",
              required = false)
          String fim,
      @ToolArg(
              name = "contaIds",
              description = "Identificadores das contas a incluir, obtidos em listar_contas.",
              required = false)
          List<String> contaIds,
      @ToolArg(
              name = "categoriaIds",
              description =
                  "Identificadores das categorias a incluir, obtidos em listar_categorias. Inclui"
                      + " as subcategorias.",
              required = false)
          List<String> categoriaIds,
      @ToolArg(
              name = "semCategoria",
              description = "true inclui os itens sem categoria, somados a categoriaIds.",
              required = false)
          Boolean semCategoria,
      @ToolArg(
              name = "transferencias",
              description =
                  "true inclui transferencias entre contas; sem categoriaIds nem semCategoria,"
                      + " retorna somente transferencias. Omitido ou false: receitas e despesas;"
                      + " sem nenhum filtro, inclui tambem as transferencias.",
              required = false)
          Boolean transferencias,
      @ToolArg(
              name = "pagina",
              description = "Numero da pagina, a partir de 1. Omitido: 1.",
              required = false)
          Integer pagina) {
    var numeroPagina = pagina == null ? 1 : pagina;
    if (numeroPagina < 1) {
      throw new ValidacaoException("pagina", "Informe um numero a partir de 1");
    }
    var usuarioId = SegurancaMcp.usuarioId(identidade);
    var periodo =
        resolverPeriodo.executar(
            usuarioId, ParametrosMcp.mes("inicio", inicio), ParametrosMcp.mes("fim", fim));
    var resultado =
        consultarTransacoes.executar(
            new ConsultarTransacoes.Comando(
                usuarioId,
                periodo.inicio(),
                periodo.fim(),
                ParametrosMcp.uuids("contaIds", contaIds),
                ParametrosMcp.uuids("categoriaIds", categoriaIds),
                Boolean.TRUE.equals(semCategoria),
                Boolean.TRUE.equals(transferencias)));

    var nomesContas = nomesContas(usuarioId);
    var categorias = categoriasDoUsuario(usuarioId);
    var itens = resultado.itens();
    var deslocamento = (long) (numeroPagina - 1) * TAMANHO_PAGINA;
    var itensDaPagina =
        deslocamento >= itens.size()
            ? List.<ConsultarTransacoes.Item>of()
            : itens.subList(
                (int) deslocamento, (int) Math.min(itens.size(), deslocamento + TAMANHO_PAGINA));
    return new ExtratoResposta(
        new PeriodoResposta(resultado.inicio().toString(), resultado.fim().toString()),
        itensDaPagina.stream().map(item -> itemExtrato(item, nomesContas, categorias)).toList(),
        numeroPagina,
        itens.size(),
        deslocamento + TAMANHO_PAGINA < itens.size());
  }

  @ToolGuardrails(input = RecusarArgumentosDesconhecidos.class)
  @Tool(
      name = "resumir_transacoes",
      description =
          "Soma receitas e despesas de um periodo, separando realizado (efetivado) de planejado"
              + " (previsto, inclusive ocorrencias recorrentes ainda nao efetivadas). Traz totais"
              + " do periodo, por mes e por categoria, com o detalhe mensal de cada categoria, das"
              + " maiores despesas para as menores. Receitas ou despesas ausentes em um grupo valem"
              + " zero. Use para analises de gastos, como 'quanto gastei por categoria em cada"
              + " mes?'. Transferencias e saldo inicial nao entram.",
      annotations =
          @Tool.Annotations(
              readOnlyHint = true,
              destructiveHint = false,
              idempotentHint = true,
              openWorldHint = false))
  public ResumoResposta resumo(
      @ToolArg(
              name = "inicio",
              description =
                  "Primeiro mes do periodo, no formato AAAA-MM. Informe junto com fim. Omitidos os"
                      + " dois: mes atual.",
              required = false)
          String inicio,
      @ToolArg(
              name = "fim",
              description =
                  "Ultimo mes do periodo, no formato AAAA-MM. Juntos, o periodo tem no maximo 12"
                      + " meses.",
              required = false)
          String fim,
      @ToolArg(
              name = "contaIds",
              description = "Identificadores das contas a incluir, obtidos em listar_contas.",
              required = false)
          List<String> contaIds,
      @ToolArg(
              name = "categoriaIds",
              description =
                  "Identificadores das categorias a incluir, obtidos em listar_categorias. Inclui"
                      + " as subcategorias.",
              required = false)
          List<String> categoriaIds,
      @ToolArg(
              name = "semCategoria",
              description = "true inclui os itens sem categoria, somados a categoriaIds.",
              required = false)
          Boolean semCategoria) {
    var usuarioId = SegurancaMcp.usuarioId(identidade);
    var resultado =
        resumirTransacoes.executar(
            new ResumirTransacoes.Comando(
                usuarioId,
                ParametrosMcp.mes("inicio", inicio),
                ParametrosMcp.mes("fim", fim),
                ParametrosMcp.uuids("contaIds", contaIds),
                ParametrosMcp.uuids("categoriaIds", categoriaIds),
                Boolean.TRUE.equals(semCategoria)));

    var categorias = categoriasDoUsuario(usuarioId);
    return new ResumoResposta(
        new PeriodoResposta(resultado.inicio().toString(), resultado.fim().toString()),
        totais(resultado.totais()),
        resultado.porMes().stream()
            .map(mes -> new TotaisMesResposta(mes.mes().toString(), totais(mes.totais())))
            .toList(),
        resultado.porCategoria().stream()
            .map(
                grupo ->
                    new TotaisCategoriaResposta(
                        categoriaResumo(grupo.categoriaId(), categorias),
                        valoresOuNulo(grupo.receitas()),
                        valoresOuNulo(grupo.despesas()),
                        grupo.meses().stream()
                            .map(
                                mes ->
                                    new TotaisCategoriaMesResposta(
                                        mes.mes().toString(),
                                        valoresOuNulo(mes.receitas()),
                                        valoresOuNulo(mes.despesas())))
                            .toList()))
            .toList());
  }

  private ItemResposta itemExtrato(
      ConsultarTransacoes.Item item,
      Map<UUID, String> nomesContas,
      Map<UUID, Categoria> categorias) {
    var categoria = item.categoriaId() == null ? null : categorias.get(item.categoriaId());
    return new ItemResposta(
        item.dataFinanceira().toString(),
        item.descricao(),
        item.valor(),
        item.tipo() == null ? null : item.tipo().name(),
        item.situacao() == null ? null : item.situacao().name(),
        item.origem().name(),
        item.operacaoId(),
        referencia(item.contaId(), nomesContas),
        item.categoriaId() == null
            ? null
            : new ReferenciaResposta(
                item.categoriaId(), categoria == null ? null : categoria.getNome()),
        referencia(item.contaContraparteId(), nomesContas),
        item.serie() == null ? null : item.serie().numeroParcela(),
        item.serie() == null ? null : item.serie().totalParcelas());
  }

  private static ReferenciaResposta referencia(UUID id, Map<UUID, String> nomes) {
    return id == null ? null : new ReferenciaResposta(id, nomes.get(id));
  }

  private static CategoriaResumoResposta categoriaResumo(
      UUID categoriaId, Map<UUID, Categoria> categorias) {
    if (categoriaId == null) {
      return new CategoriaResumoResposta(null, SEM_CATEGORIA, null, null);
    }
    var categoria = categorias.get(categoriaId);
    var pai = categoria == null ? null : categoria.getCategoriaPai();
    return new CategoriaResumoResposta(
        categoriaId,
        categoria == null ? null : categoria.getNome(),
        pai == null ? null : pai.getId(),
        pai == null ? null : pai.getNome());
  }

  private static TotaisResposta totais(ResumirTransacoes.Totais totais) {
    return new TotaisResposta(
        valores(totais.receitas()), valores(totais.despesas()), valores(totais.resultado()));
  }

  private static ValoresResposta valoresOuNulo(ResumirTransacoes.Valores valores) {
    return valores.realizado().signum() == 0 && valores.planejado().signum() == 0
        ? null
        : valores(valores);
  }

  private static ValoresResposta valores(ResumirTransacoes.Valores valores) {
    return new ValoresResposta(valores.realizado(), valores.planejado());
  }

  private Map<UUID, String> nomesContas(UUID usuarioId) {
    return listarContas.executar(usuarioId).stream()
        .collect(Collectors.toMap(ContaResultado::id, ContaResultado::nome));
  }

  private Map<UUID, Categoria> categoriasDoUsuario(UUID usuarioId) {
    return listarCategorias.executar(usuarioId, null).stream()
        .collect(Collectors.toMap(Categoria::getId, Function.identity(), (a, b) -> a));
  }
}
