package com.joaovpg.economize.tokenacesso.http;

import com.joaovpg.economize.tokenacesso.http.dto.request.CriarTokenAcessoRequest;
import com.joaovpg.economize.tokenacesso.http.dto.response.CriacaoTokenAcessoResponse;
import com.joaovpg.economize.tokenacesso.http.dto.response.TokenAcessoResponse;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.ParameterIn;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.headers.Header;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.ExampleObject;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.parameters.RequestBody;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.resteasy.reactive.RestResponse;

@Path("/tokens-acesso")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("usuario")
public interface TokenAcessoResourceApi {
  @POST
  @Tag(name = "Tokens de acesso")
  @Operation(
      operationId = "criarTokenAcesso",
      summary = "Cria um token de acesso pessoal",
      description =
          "Cria um token para ferramentas externas, como agentes de IA, consultarem os dados do "
              + "usuário autenticado pelo MCP. Exige a senha atual. O segredo `token` aparece só "
              + "nesta resposta. O limite é de 10 tokens ativos; revogados e expirados não contam.")
  @APIResponse(
      responseCode = "201",
      description = "Token criado. O segredo é devolvido apenas nesta resposta.",
      headers =
          @Header(
              name = "Cache-Control",
              description = "Sempre `no-store`, pois a resposta contém o segredo.",
              schema = @Schema(type = SchemaType.STRING)),
      content =
          @Content(
              mediaType = MediaType.APPLICATION_JSON,
              schema = @Schema(implementation = CriacaoTokenAcessoResponse.class)))
  @APIResponse(
      responseCode = "400",
      description =
          "Dados inválidos: nome vazio, dias fora de 1 a 365, lista de escopos vazia ou escopo"
              + " desconhecido.")
  @APIResponse(responseCode = "404", description = "Usuário não encontrado.")
  @APIResponse(
      responseCode = "422",
      description =
          "Senha incorreta (`SENHA_INCORRETA`) ou limite de tokens ativos atingido"
              + " (`LIMITE_TOKENS_ATIVOS`).")
  RestResponse<CriacaoTokenAcessoResponse> criar(
      @Valid @RequestBody(
              description = "Dados do novo token.",
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON,
                      schema = @Schema(implementation = CriarTokenAcessoRequest.class),
                      examples =
                          @ExampleObject(
                              name = "tokenLeitura",
                              value =
                                  "{\"nome\":\"Agente de finanças\",\"senha\":\"senha-segura\","
                                      + "\"diasValidade\":90,\"escopos\":[\"financas:leitura\"]}")))
          CriarTokenAcessoRequest request);

  @GET
  @Tag(name = "Tokens de acesso")
  @Operation(
      operationId = "listarTokensAcesso",
      summary = "Lista os tokens de acesso pessoal",
      description =
          "Retorna todos os tokens do usuário autenticado, inclusive revogados e expirados, do mais"
              + " recente ao mais antigo. Não inclui o segredo.")
  @APIResponse(
      responseCode = "200",
      description = "Tokens consultados com sucesso.",
      content =
          @Content(
              mediaType = MediaType.APPLICATION_JSON,
              schema =
                  @Schema(type = SchemaType.ARRAY, implementation = TokenAcessoResponse.class)))
  @APIResponse(responseCode = "401", description = "Usuário não autenticado.")
  List<TokenAcessoResponse> listar();

  @DELETE
  @Path("/{tokenId}")
  @Tag(name = "Tokens de acesso")
  @Operation(
      operationId = "revogarTokenAcesso",
      summary = "Revoga um token de acesso pessoal",
      description =
          "Revoga o token imediatamente e preserva o registro. Repetir a operação é idempotente e"
              + " mantém a data da primeira revogação. Token de outro usuário é tratado como"
              + " recurso não encontrado.")
  @APIResponse(responseCode = "204", description = "Token revogado.")
  @APIResponse(responseCode = "404", description = "Token não encontrado.")
  RestResponse<Void> revogar(
      @PathParam("tokenId")
          @Parameter(
              name = "tokenId",
              in = ParameterIn.PATH,
              description = "Identificador do token.",
              required = true,
              schema = @Schema(implementation = UUID.class))
          UUID tokenId);
}
