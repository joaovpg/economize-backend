package com.joaovpg.economize.shared.mcp;

import io.quarkiverse.mcp.server.ToolCallException;
import io.quarkiverse.mcp.server.ToolInputGuardrail;
import io.quarkiverse.mcp.server.ToolManager.ToolArgument;
import jakarta.inject.Singleton;
import java.util.stream.Collectors;

/**
 * Sem esta recusa, um filtro com nome errado seria ignorado e o agente apresentaria os dados de
 * outro periodo ou de todas as contas como se fossem os pedidos.
 */
@Singleton
public class RecusarArgumentosDesconhecidos implements ToolInputGuardrail {
  @Override
  public void apply(ToolInputContext contexto) {
    var aceitos =
        contexto.getTool().arguments().stream().map(ToolArgument::name).collect(Collectors.toSet());
    var argumentos = contexto.getArguments();
    if (argumentos != null && !aceitos.containsAll(argumentos.fieldNames())) {
      throw new ToolCallException(
          "Argumento desconhecido. Argumentos aceitos: "
              + aceitos.stream().sorted().collect(Collectors.joining(", ")));
    }
  }
}
