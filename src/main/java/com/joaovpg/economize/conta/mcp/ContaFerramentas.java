package com.joaovpg.economize.conta.mcp;

import com.joaovpg.economize.conta.application.ListarContas;
import com.joaovpg.economize.conta.mcp.dto.ListagemContasResposta;
import com.joaovpg.economize.conta.mcp.dto.ListagemContasResposta.ContaResposta;
import com.joaovpg.economize.shared.mcp.FerramentaMcp;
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
public class ContaFerramentas {
  private final ListarContas listarContas;
  private final SecurityIdentity identidade;

  public ContaFerramentas(ListarContas listarContas, SecurityIdentity identidade) {
    this.listarContas = listarContas;
    this.identidade = identidade;
  }

  @ToolGuardrails(input = RecusarArgumentosDesconhecidos.class)
  @Tool(
      name = "listar_contas",
      description =
          "Lista as contas financeiras do Usuario, com moeda e situacao. Use antes de consultar"
              + " saldos ou transacoes por conta, para obter os ids e os nomes das contas.",
      annotations =
          @Tool.Annotations(
              readOnlyHint = true,
              destructiveHint = false,
              idempotentHint = true,
              openWorldHint = false))
  public ListagemContasResposta listar(
      @ToolArg(
              name = "ativo",
              description =
                  "true lista somente contas ativas; false, somente inativas; omitido, todas.",
              required = false)
          Boolean ativo) {
    var usuarioId = SegurancaMcp.usuarioId(identidade);
    var contas =
        ativo == null ? listarContas.executar(usuarioId) : listarContas.executar(usuarioId, ativo);
    return new ListagemContasResposta(
        contas.stream()
            .map(conta -> new ContaResposta(conta.id(), conta.nome(), conta.moeda(), conta.ativo()))
            .toList());
  }
}
