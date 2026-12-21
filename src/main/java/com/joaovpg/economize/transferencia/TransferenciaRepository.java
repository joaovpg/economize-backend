package com.joaovpg.economize.transferencia;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
public class TransferenciaRepository implements PanacheRepositoryBase<Transferencia, UUID> {
  public Optional<Transferencia> buscarDoUsuarioParaEdicao(UUID transferenciaId, UUID usuarioId) {
    return find("id = ?1 and usuario.id = ?2", transferenciaId, usuarioId)
        .withLock(LockModeType.PESSIMISTIC_WRITE)
        .firstResultOptional();
  }

  public List<Transferencia> consultar(
      UUID usuarioId, LocalDate inicio, LocalDate fim, Set<UUID> contaIds) {
    var parametros = new HashMap<String, Object>();
    parametros.put("usuarioId", usuarioId);
    parametros.put("inicio", inicio);
    parametros.put("fim", fim);
    var filtroContas = "";
    if (!contaIds.isEmpty()) {
      filtroContas = " and (f.contaOrigem.id in :contaIds or f.contaDestino.id in :contaIds)";
      parametros.put("contaIds", contaIds);
    }
    var consulta =
        getEntityManager()
            .createQuery(
                """
                select f from Transferencia f
                join fetch f.transacaoSaida
                join fetch f.transacaoEntrada
                where f.usuario.id = :usuarioId
                  and f.dataFinanceira between :inicio and :fim
                """
                    + filtroContas
                    + " order by f.dataFinanceira, f.id",
                Transferencia.class);
    parametros.forEach(consulta::setParameter);
    return consulta.getResultList();
  }

  /** Impacto acumulado por Conta financeira; contas sem Transferencias ficam ausentes. */
  public Map<UUID, BigDecimal> somarImpactoPorContaAte(
      UUID usuarioId, LocalDate fim, Set<UUID> contaIds) {
    var impactos = somarLadoPorContaAte(usuarioId, fim, contaIds, "contaDestino");
    somarLadoPorContaAte(usuarioId, fim, contaIds, "contaOrigem")
        .forEach((contaId, saidas) -> impactos.merge(contaId, saidas.negate(), BigDecimal::add));
    return impactos;
  }

  private Map<UUID, BigDecimal> somarLadoPorContaAte(
      UUID usuarioId, LocalDate fim, Set<UUID> contaIds, String conta) {
    var hql =
        "select f."
            + conta
            + ".id, sum(f.valor) from Transferencia f "
            + "where f.usuario.id = :usuarioId and f.dataFinanceira <= :fim";
    if (!contaIds.isEmpty()) {
      hql += " and f." + conta + ".id in :contaIds";
    }
    hql += " group by f." + conta + ".id";
    var consulta =
        getEntityManager()
            .createQuery(hql, Object[].class)
            .setParameter("usuarioId", usuarioId)
            .setParameter("fim", fim);
    if (!contaIds.isEmpty()) {
      consulta.setParameter("contaIds", contaIds);
    }
    var totais = new HashMap<UUID, BigDecimal>();
    for (var linha : consulta.getResultList()) {
      totais.put((UUID) linha[0], (BigDecimal) linha[1]);
    }
    return totais;
  }
}
