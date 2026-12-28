package com.joaovpg.economize.tokenacesso.security;

import com.joaovpg.economize.shared.http.security.RotasMcp;
import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.vertx.http.runtime.security.ChallengeData;
import io.quarkus.vertx.http.runtime.security.HttpAuthenticationMechanism;
import io.quarkus.vertx.http.runtime.security.HttpCredentialTransport;
import io.smallrye.mutiny.Uni;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;

/**
 * Autentica /mcp por Authorization: Bearer com Token de acesso pessoal. Prioridade acima do
 * mecanismo de cookie: uma credencial Bearer invalida falha aqui, e nao chega ao JWT padrao do
 * SmallRye, que aceitaria um JWT de sessao.
 */
@ApplicationScoped
public class MecanismoAutenticacaoTokenAcesso implements HttpAuthenticationMechanism {
  private static final String ESQUEMA_BEARER = "Bearer ";

  @Override
  public Uni<SecurityIdentity> authenticate(
      RoutingContext context, IdentityProviderManager identityProviderManager) {
    if (!RotasMcp.ehRotaMcp(context.normalizedPath())) {
      return Uni.createFrom().nullItem();
    }
    var authorization = context.request().getHeader("Authorization");
    if (authorization == null) {
      return Uni.createFrom().nullItem();
    }
    if (!authorization.regionMatches(true, 0, ESQUEMA_BEARER, 0, ESQUEMA_BEARER.length())) {
      return Uni.createFrom().failure(new AuthenticationFailedException("Credencial invalida"));
    }
    var segredo = authorization.substring(ESQUEMA_BEARER.length());
    return identityProviderManager.authenticate(new AutenticacaoTokenAcessoRequest(segredo));
  }

  @Override
  public Set<Class<? extends io.quarkus.security.identity.request.AuthenticationRequest>>
      getCredentialTypes() {
    return Set.of(AutenticacaoTokenAcessoRequest.class);
  }

  @Override
  public Uni<ChallengeData> getChallenge(RoutingContext context) {
    if (!RotasMcp.ehRotaMcp(context.normalizedPath())) {
      return Uni.createFrom().nullItem();
    }
    return Uni.createFrom().item(new ChallengeData(401, "WWW-Authenticate", "Bearer"));
  }

  @Override
  public Uni<HttpCredentialTransport> getCredentialTransport(RoutingContext context) {
    return Uni.createFrom()
        .item(new HttpCredentialTransport(HttpCredentialTransport.Type.AUTHORIZATION, "Bearer"));
  }

  @Override
  public int getPriority() {
    return 1200;
  }
}
