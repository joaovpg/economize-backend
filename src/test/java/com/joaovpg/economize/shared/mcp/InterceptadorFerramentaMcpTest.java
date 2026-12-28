package com.joaovpg.economize.shared.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.joaovpg.economize.shared.exception.RecursoNaoEncontradoException;
import com.joaovpg.economize.shared.exception.ValidacaoException;
import io.quarkiverse.mcp.server.ToolCallException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.interceptor.InvocationContext;
import java.lang.reflect.Method;
import java.security.Principal;
import java.time.Clock;
import java.util.UUID;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.junit.jupiter.api.Test;

/** Traducao de excecoes e identidade do interceptor, sem subir o Quarkus. */
class InterceptadorFerramentaMcpTest {
  private static final String MENSAGEM_ERRO_INTERNO =
      "Erro interno ao executar a ferramenta. Tente novamente mais tarde.";
  private static final String MENSAGEM_TIMEOUT =
      "A consulta excedeu o tempo limite. Tente novamente.";

  private final UUID usuarioId = UUID.randomUUID();
  private final UUID tokenId = UUID.randomUUID();

  @Test
  void devolveOResultadoDaFerramentaQuandoNaoHaErro() throws Exception {
    var resultado = interceptador().executar(contexto(() -> "ok"));

    assertEquals("ok", resultado);
  }

  @Test
  void erroInesperadoDevolveMensagemGenericaSemDetalhesInternos() {
    var erro =
        assertThrows(
            ToolCallException.class,
            () ->
                interceptador()
                    .executar(
                        contexto(
                            () -> {
                              throw new IllegalStateException("SELECT * FROM TB001 falhou");
                            })));

    assertEquals(MENSAGEM_ERRO_INTERNO, erro.getMessage());
    assertFalse(erro.getMessage().contains("SELECT"));
  }

  @Test
  void validacaoViraErroDoCampo() {
    var erro =
        assertThrows(
            ToolCallException.class,
            () ->
                interceptador()
                    .executar(
                        contexto(
                            () -> {
                              throw new ValidacaoException("data", "Use o formato AAAA-MM-DD");
                            })));

    assertEquals("data: Use o formato AAAA-MM-DD", erro.getMessage());
  }

  @Test
  void recursoAlheioOuInexistenteViraMensagemDoDominio() {
    var erro =
        assertThrows(
            ToolCallException.class,
            () ->
                interceptador()
                    .executar(
                        contexto(
                            () -> {
                              throw new RecursoNaoEncontradoException(
                                  "RECURSO_NAO_ENCONTRADO", "Recurso nao encontrado");
                            })));

    assertEquals("Recurso nao encontrado", erro.getMessage());
  }

  @Test
  void tempoExcedidoViraMensagemDeTimeout() {
    var erro =
        assertThrows(
            ToolCallException.class,
            () ->
                interceptador()
                    .executar(
                        contexto(
                            () -> {
                              throw new TimeoutException("tempo interno");
                            })));

    assertEquals(MENSAGEM_TIMEOUT, erro.getMessage());
  }

  @Test
  void erroDeFerramentaPassaSemAlteracao() {
    var erro =
        assertThrows(
            ToolCallException.class,
            () ->
                interceptador()
                    .executar(
                        contexto(
                            () -> {
                              throw new ToolCallException("mensagem da ferramenta");
                            })));

    assertEquals("mensagem da ferramenta", erro.getMessage());
  }

  private InterceptadorFerramentaMcp interceptador() {
    var interceptador = new InterceptadorFerramentaMcp();
    definirCampo(interceptador, "identidade", identidade());
    definirCampo(interceptador, "limitador", new LimitadorChamadasMcp(60, Clock.systemUTC()));
    return interceptador;
  }

  private SecurityIdentity identidade() {
    Principal principal = () -> usuarioId.toString();
    return (SecurityIdentity)
        java.lang.reflect.Proxy.newProxyInstance(
            SecurityIdentity.class.getClassLoader(),
            new Class<?>[] {SecurityIdentity.class},
            (proxy, metodo, argumentos) ->
                switch (metodo.getName()) {
                  case "getPrincipal" -> principal;
                  case "getAttribute" -> tokenId.toString();
                  case "hasRole" -> true;
                  default -> null;
                });
  }

  private static InvocationContext contexto(Acao acao) {
    return (InvocationContext)
        java.lang.reflect.Proxy.newProxyInstance(
            InvocationContext.class.getClassLoader(),
            new Class<?>[] {InvocationContext.class},
            (proxy, metodo, argumentos) ->
                switch (metodo.getName()) {
                  case "proceed" -> acao.executar();
                  case "getMethod" -> ferramentaDeTeste();
                  default -> null;
                });
  }

  private static Method ferramentaDeTeste() {
    try {
      return FerramentaDeTeste.class.getDeclaredMethod("rodar");
    } catch (NoSuchMethodException excecao) {
      throw new IllegalStateException(excecao);
    }
  }

  private static void definirCampo(Object alvo, String nome, Object valor) {
    try {
      var campo = alvo.getClass().getDeclaredField(nome);
      campo.setAccessible(true);
      campo.set(alvo, valor);
    } catch (ReflectiveOperationException excecao) {
      throw new IllegalStateException(excecao);
    }
  }

  @FunctionalInterface
  private interface Acao {
    Object executar() throws Exception;
  }

  static final class FerramentaDeTeste {
    public String rodar() {
      return "";
    }
  }
}
