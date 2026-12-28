package com.joaovpg.economize.tokenacesso.security;

import com.joaovpg.economize.shared.exception.AutenticacaoException;
import com.joaovpg.economize.shared.mcp.SegurancaMcp;
import com.joaovpg.economize.tokenacesso.application.AutenticarTokenAcesso;
import com.joaovpg.economize.tokenacesso.domain.EscopoTokenAcesso;
import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.stream.Collectors;

@ApplicationScoped
public class ProvedorIdentidadeTokenAcesso
    implements IdentityProvider<AutenticacaoTokenAcessoRequest> {
  private final AutenticarTokenAcesso autenticarTokenAcesso;

  public ProvedorIdentidadeTokenAcesso(AutenticarTokenAcesso autenticarTokenAcesso) {
    this.autenticarTokenAcesso = autenticarTokenAcesso;
  }

  @Override
  public Class<AutenticacaoTokenAcessoRequest> getRequestType() {
    return AutenticacaoTokenAcessoRequest.class;
  }

  /**
   * A consulta ao banco roda em worker, fora da event loop. Somente falhas de credencial viram 401.
   */
  @Override
  public Uni<SecurityIdentity> authenticate(
      AutenticacaoTokenAcessoRequest request, AuthenticationRequestContext context) {
    return context.runBlocking(() -> identidade(request.segredo()));
  }

  private SecurityIdentity identidade(String segredo) {
    try {
      var resultado = autenticarTokenAcesso.executar(new AutenticarTokenAcesso.Comando(segredo));
      return QuarkusSecurityIdentity.builder()
          .setPrincipal(new QuarkusPrincipal(resultado.usuarioId().toString()))
          .addAttribute(SegurancaMcp.ATRIBUTO_TOKEN_ID, resultado.tokenId().toString())
          .addRoles(
              resultado.escopos().stream()
                  .map(EscopoTokenAcesso::valor)
                  .collect(Collectors.toSet()))
          .build();
    } catch (AutenticacaoException exception) {
      throw new AuthenticationFailedException(exception.getMessage());
    }
  }
}
