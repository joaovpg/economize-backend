package com.joaovpg.economize.categoria.mcp;

import com.joaovpg.economize.categoria.application.ListarCategorias;
import com.joaovpg.economize.categoria.mcp.dto.ListagemCategoriasResposta;
import com.joaovpg.economize.categoria.mcp.dto.ListagemCategoriasResposta.CategoriaResposta;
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
public class CategoriaFerramentas {
  private final ListarCategorias listarCategorias;
  private final SecurityIdentity identidade;

  public CategoriaFerramentas(ListarCategorias listarCategorias, SecurityIdentity identidade) {
    this.listarCategorias = listarCategorias;
    this.identidade = identidade;
  }

  @ToolGuardrails(input = RecusarArgumentosDesconhecidos.class)
  @Tool(
      name = "listar_categorias",
      description =
          "Lista as categorias de receitas e despesas do Usuario, com a categoria pai de cada uma."
              + " Use para entender a hierarquia antes de filtrar transacoes ou resumos por"
              + " categoria.",
      annotations =
          @Tool.Annotations(
              readOnlyHint = true,
              destructiveHint = false,
              idempotentHint = true,
              openWorldHint = false))
  public ListagemCategoriasResposta listar(
      @ToolArg(
              name = "ativo",
              description =
                  "true lista somente categorias ativas; false, somente inativas; omitido, todas.",
              required = false)
          Boolean ativo) {
    var categorias = listarCategorias.executar(SegurancaMcp.usuarioId(identidade), ativo);
    return new ListagemCategoriasResposta(
        categorias.stream()
            .map(
                categoria ->
                    new CategoriaResposta(
                        categoria.getId(),
                        categoria.getNome(),
                        categoria.getCategoriaPai() == null
                            ? null
                            : categoria.getCategoriaPai().getId(),
                        categoria.isAtivo()))
            .toList());
  }
}
