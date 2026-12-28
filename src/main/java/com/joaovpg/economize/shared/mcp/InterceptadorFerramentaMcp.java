package com.joaovpg.economize.shared.mcp;

import com.joaovpg.economize.shared.exception.RecursoNaoEncontradoException;
import com.joaovpg.economize.shared.exception.RegraNegocioException;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import io.quarkiverse.mcp.server.Tool;
import io.quarkiverse.mcp.server.ToolCallException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import java.util.UUID;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

/**
 * Executa por fora do {@code @RolesAllowed} e do {@code @Timeout}. Confere o escopo antes do
 * Quarkus porque a extensao MCP devolveria ao agente o nome da classe da excecao de seguranca.
 * Nunca registra argumentos, valores nem o segredo do token (ADR 0008).
 */
@FerramentaMcp
@Interceptor
@Priority(Interceptor.Priority.PLATFORM_BEFORE + 100)
public class InterceptadorFerramentaMcp {
  private static final Logger LOG = Logger.getLogger(InterceptadorFerramentaMcp.class);
  private static final String MENSAGEM_ERRO_INTERNO =
      "Erro interno ao executar a ferramenta. Tente novamente mais tarde.";
  private static final String MENSAGEM_SEM_ESCOPO =
      "O token de acesso nao possui o escopo " + SegurancaMcp.ESCOPO_LEITURA + ".";
  private static final String MENSAGEM_TIMEOUT =
      "A consulta excedeu o tempo limite. Tente novamente.";

  @Inject SecurityIdentity identidade;
  @Inject LimitadorChamadasMcp limitador;

  @AroundInvoke
  Object executar(InvocationContext contexto) throws Exception {
    var ferramenta = nomeFerramenta(contexto);
    var usuarioId = SegurancaMcp.usuarioId(identidade);
    var tokenId = SegurancaMcp.tokenId(identidade);
    var inicio = System.nanoTime();
    var desfecho = "ERRO_INTERNO";
    MDC.put("traceId", UUID.randomUUID().toString());
    MDC.put("usuarioId", usuarioId.toString());
    MDC.put("tokenId", tokenId.toString());
    try {
      var espera = limitador.registrar(tokenId);
      if (espera.isPresent()) {
        desfecho = "LIMITE_EXCEDIDO";
        var segundos = Math.max(1, (long) Math.ceil(espera.get().toMillis() / 1000.0));
        throw new ToolCallException(
            "Limite de chamadas excedido. Tente novamente em %d segundos.".formatted(segundos));
      }
      if (!identidade.hasRole(SegurancaMcp.ESCOPO_LEITURA)) {
        desfecho = "SEM_ESCOPO";
        throw new ToolCallException(MENSAGEM_SEM_ESCOPO);
      }
      var resultado = contexto.proceed();
      desfecho = "SUCESSO";
      return resultado;
    } catch (ToolCallException excecao) {
      if ("ERRO_INTERNO".equals(desfecho)) {
        desfecho = "ERRO_FERRAMENTA";
      }
      throw excecao;
    } catch (ValidacaoException excecao) {
      desfecho = "ERRO_VALIDACAO";
      throw new ToolCallException(excecao.campo() + ": " + excecao.getMessage());
    } catch (RecursoNaoEncontradoException excecao) {
      desfecho = "RECURSO_NAO_ENCONTRADO";
      throw new ToolCallException(excecao.getMessage());
    } catch (RegraNegocioException excecao) {
      desfecho = "REGRA_NEGOCIO";
      throw new ToolCallException(excecao.getMessage());
    } catch (TimeoutException excecao) {
      desfecho = "TIMEOUT";
      throw new ToolCallException(MENSAGEM_TIMEOUT);
    } catch (Exception excecao) {
      LOG.errorf(excecao, "Erro inesperado na ferramenta MCP %s", ferramenta);
      throw new ToolCallException(MENSAGEM_ERRO_INTERNO);
    } finally {
      var duracaoMs = (System.nanoTime() - inicio) / 1_000_000;
      LOG.infof(
          "Ferramenta MCP %s concluida: resultado=%s duracaoMs=%d",
          ferramenta, desfecho, duracaoMs);
      MDC.remove("tokenId");
      MDC.remove("usuarioId");
      MDC.remove("traceId");
    }
  }

  private static String nomeFerramenta(InvocationContext contexto) {
    var anotacao = contexto.getMethod().getAnnotation(Tool.class);
    return anotacao != null ? anotacao.name() : contexto.getMethod().getName();
  }
}
