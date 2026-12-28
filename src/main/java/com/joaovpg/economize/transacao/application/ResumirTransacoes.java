package com.joaovpg.economize.transacao.application;

import com.joaovpg.economize.transacao.domain.OrigemItemConsulta;
import com.joaovpg.economize.transacao.domain.SituacaoTransacao;
import com.joaovpg.economize.transacao.domain.TipoTransacao;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Agrega em memoria o extrato de {@link ConsultarTransacoes}: receitas e despesas positivas,
 * separadas em realizado (EFETIVADA) e planejado (PLANEJADA ou ocorrencia virtual). Transferencias
 * e saldo inicial ficam de fora.
 */
@ApplicationScoped
public class ResumirTransacoes {
  private static final int ESCALA_MONETARIA = 4;
  private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(ESCALA_MONETARIA);
  private static final Comparator<TotaisCategoria> MAIORES_DESPESAS_PRIMEIRO =
      Comparator.comparing((TotaisCategoria grupo) -> grupo.despesas().total())
          .reversed()
          .thenComparing(
              TotaisCategoria::categoriaId, Comparator.nullsFirst(Comparator.naturalOrder()));

  private final ResolverPeriodoConsulta resolverPeriodo;
  private final ConsultarTransacoes consultarTransacoes;

  public ResumirTransacoes(
      ResolverPeriodoConsulta resolverPeriodo, ConsultarTransacoes consultarTransacoes) {
    this.resolverPeriodo = resolverPeriodo;
    this.consultarTransacoes = consultarTransacoes;
  }

  @Transactional(Transactional.TxType.SUPPORTS)
  public Resultado executar(Comando comando) {
    var periodo = resolverPeriodo.executar(comando.usuarioId(), comando.inicio(), comando.fim());
    var extrato =
        consultarTransacoes.executar(
            new ConsultarTransacoes.Comando(
                comando.usuarioId(),
                periodo.inicio(),
                periodo.fim(),
                comando.contaIds(),
                comando.categoriaIds(),
                comando.semCategoria(),
                false));

    var porMes = new TreeMap<YearMonth, Soma>();
    var porCategoria = new HashMap<UUID, TreeMap<YearMonth, Soma>>();
    for (var item : extrato.itens()) {
      if (!ehMovimentoFinanceiro(item)) {
        continue;
      }
      var mes = YearMonth.from(item.dataFinanceira());
      porMes.computeIfAbsent(mes, _ -> new Soma()).adicionar(item);
      porCategoria
          .computeIfAbsent(item.categoriaId(), _ -> new TreeMap<>())
          .computeIfAbsent(mes, _ -> new Soma())
          .adicionar(item);
    }

    return new Resultado(
        extrato.inicio(),
        extrato.fim(),
        total(porMes).totais(),
        porMes.entrySet().stream()
            .map(entrada -> new TotaisMes(entrada.getKey(), entrada.getValue().totais()))
            .toList(),
        porCategoria.entrySet().stream()
            .map(entrada -> totaisCategoria(entrada.getKey(), entrada.getValue()))
            .sorted(MAIORES_DESPESAS_PRIMEIRO)
            .toList());
  }

  private static TotaisCategoria totaisCategoria(UUID categoriaId, Map<YearMonth, Soma> meses) {
    var total = total(meses);
    return new TotaisCategoria(
        categoriaId,
        total.receitas(),
        total.despesas(),
        meses.entrySet().stream()
            .map(
                entrada ->
                    new TotaisCategoriaMes(
                        entrada.getKey(),
                        entrada.getValue().receitas(),
                        entrada.getValue().despesas()))
            .toList());
  }

  private static Soma total(Map<YearMonth, Soma> meses) {
    return meses.values().stream().reduce(new Soma(), Soma::somar);
  }

  private static boolean ehMovimentoFinanceiro(ConsultarTransacoes.Item item) {
    return item.origem() != OrigemItemConsulta.TRANSFERENCIA
        && item.origem() != OrigemItemConsulta.SALDO_INICIAL_CONTA;
  }

  public record Comando(
      UUID usuarioId,
      YearMonth inicio,
      YearMonth fim,
      List<UUID> contaIds,
      List<UUID> categoriaIds,
      boolean semCategoria) {}

  public record Resultado(
      YearMonth inicio,
      YearMonth fim,
      Totais totais,
      List<TotaisMes> porMes,
      List<TotaisCategoria> porCategoria) {}

  /**
   * Realizado e planejado de um mesmo grupo. Despesas sao positivas e o resultado e receitas menos
   * despesas.
   */
  public record Valores(BigDecimal realizado, BigDecimal planejado) {
    public BigDecimal total() {
      return realizado.add(planejado);
    }
  }

  public record Totais(Valores receitas, Valores despesas, Valores resultado) {}

  public record TotaisMes(YearMonth mes, Totais totais) {}

  /** Totais do periodo e de cada mes com movimento. Categoria nula: itens sem Categoria. */
  public record TotaisCategoria(
      UUID categoriaId, Valores receitas, Valores despesas, List<TotaisCategoriaMes> meses) {}

  public record TotaisCategoriaMes(YearMonth mes, Valores receitas, Valores despesas) {}

  private static final class Soma {
    private BigDecimal receitasRealizadas = ZERO;
    private BigDecimal receitasPlanejadas = ZERO;
    private BigDecimal despesasRealizadas = ZERO;
    private BigDecimal despesasPlanejadas = ZERO;

    void adicionar(ConsultarTransacoes.Item item) {
      var efetivada = item.situacao() == SituacaoTransacao.EFETIVADA;
      if (item.tipo() == TipoTransacao.RECEITA) {
        if (efetivada) {
          receitasRealizadas = receitasRealizadas.add(item.valor());
        } else {
          receitasPlanejadas = receitasPlanejadas.add(item.valor());
        }
      } else {
        var despesa = item.valor().negate();
        if (efetivada) {
          despesasRealizadas = despesasRealizadas.add(despesa);
        } else {
          despesasPlanejadas = despesasPlanejadas.add(despesa);
        }
      }
    }

    Soma somar(Soma outra) {
      var soma = new Soma();
      soma.receitasRealizadas = receitasRealizadas.add(outra.receitasRealizadas);
      soma.receitasPlanejadas = receitasPlanejadas.add(outra.receitasPlanejadas);
      soma.despesasRealizadas = despesasRealizadas.add(outra.despesasRealizadas);
      soma.despesasPlanejadas = despesasPlanejadas.add(outra.despesasPlanejadas);
      return soma;
    }

    Valores receitas() {
      return new Valores(monetario(receitasRealizadas), monetario(receitasPlanejadas));
    }

    Valores despesas() {
      return new Valores(monetario(despesasRealizadas), monetario(despesasPlanejadas));
    }

    Totais totais() {
      return new Totais(
          receitas(),
          despesas(),
          new Valores(
              monetario(receitasRealizadas.subtract(despesasRealizadas)),
              monetario(receitasPlanejadas.subtract(despesasPlanejadas))));
    }

    private static BigDecimal monetario(BigDecimal valor) {
      return valor.setScale(ESCALA_MONETARIA, RoundingMode.UNNECESSARY);
    }
  }
}
