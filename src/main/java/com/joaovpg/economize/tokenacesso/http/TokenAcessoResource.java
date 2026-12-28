package com.joaovpg.economize.tokenacesso.http;

import com.joaovpg.economize.shared.http.erro.LogHttpErrors;
import com.joaovpg.economize.tokenacesso.application.CriarTokenAcesso;
import com.joaovpg.economize.tokenacesso.application.ListarTokensAcesso;
import com.joaovpg.economize.tokenacesso.application.RevogarTokenAcesso;
import com.joaovpg.economize.tokenacesso.http.dto.request.CriarTokenAcessoRequest;
import com.joaovpg.economize.tokenacesso.http.dto.response.CriacaoTokenAcessoResponse;
import com.joaovpg.economize.tokenacesso.http.dto.response.TokenAcessoResponse;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.resteasy.reactive.RestResponse;

@LogHttpErrors
public class TokenAcessoResource implements TokenAcessoResourceApi {
  private final CriarTokenAcesso criarTokenAcesso;
  private final ListarTokensAcesso listarTokensAcesso;
  private final RevogarTokenAcesso revogarTokenAcesso;
  private final TokenAcessoHttpMapper mapper;
  private final JsonWebToken token;

  TokenAcessoResource(
      CriarTokenAcesso criarTokenAcesso,
      ListarTokensAcesso listarTokensAcesso,
      RevogarTokenAcesso revogarTokenAcesso,
      TokenAcessoHttpMapper mapper,
      JsonWebToken token) {
    this.criarTokenAcesso = criarTokenAcesso;
    this.listarTokensAcesso = listarTokensAcesso;
    this.revogarTokenAcesso = revogarTokenAcesso;
    this.mapper = mapper;
    this.token = token;
  }

  @Override
  @Timeout
  public RestResponse<CriacaoTokenAcessoResponse> criar(CriarTokenAcessoRequest request) {
    var resultado = criarTokenAcesso.executar(mapper.toCommand(usuarioId(), request));
    var resposta = mapper.toResponse(resultado.token(), resultado.segredo());
    return RestResponse.ResponseBuilder.<CriacaoTokenAcessoResponse>create(
            RestResponse.Status.CREATED)
        .entity(resposta)
        .header("Cache-Control", "no-store")
        .build();
  }

  @Override
  @Timeout
  public List<TokenAcessoResponse> listar() {
    return listarTokensAcesso.executar(usuarioId()).stream().map(mapper::toResponse).toList();
  }

  @Override
  @Timeout
  public RestResponse<Void> revogar(UUID tokenId) {
    revogarTokenAcesso.executar(usuarioId(), tokenId);
    return RestResponse.noContent();
  }

  private UUID usuarioId() {
    return UUID.fromString(token.getSubject());
  }
}
