package com.joaovpg.economize.tokenacesso.security;

import com.joaovpg.economize.shared.http.security.RotasMcp;
import io.quarkus.security.AuthenticationFailedException;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * Responde 401 sem corpo quando o Token de acesso pessoal e recusado em /mcp. A resposta padrao
 * traria o nome da classe da excecao.
 */
@ApplicationScoped
public class FalhaAutenticacaoMcpHandler {
  void registrar(@Observes Router router) {
    router.route().order(Integer.MIN_VALUE).failureHandler(this::tratar);
  }

  private void tratar(RoutingContext contexto) {
    if (!(contexto.failure() instanceof AuthenticationFailedException)
        || !RotasMcp.ehRotaMcp(contexto.normalizedPath())
        || contexto.response().ended()) {
      contexto.next();
      return;
    }
    contexto.response().setStatusCode(401).putHeader("WWW-Authenticate", "Bearer").end();
  }
}
