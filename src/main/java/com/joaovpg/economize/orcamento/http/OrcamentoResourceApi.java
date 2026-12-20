package com.joaovpg.economize.orcamento.http;

import com.joaovpg.economize.orcamento.http.dto.request.CadastrarOrcamentoRequest;
import com.joaovpg.economize.orcamento.http.dto.request.EditarOrcamentoRequest;
import com.joaovpg.economize.orcamento.http.dto.response.OrcamentoResponse;
import com.joaovpg.economize.orcamento.http.dto.response.PeriodoOrcamentoResponse;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.ParameterIn;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.ExampleObject;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.parameters.RequestBody;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponseSchema;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.resteasy.reactive.RestResponse;

@Path("/orcamentos")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RolesAllowed("usuario")
public interface OrcamentoResourceApi {
  @POST
  @Tag(name = "Orçamentos")
  @Operation(
      operationId = "cadastrarOrcamento",
      summary = "Cadastra um orçamento",
      description =
          "Cria um orçamento do usuário autenticado com um limite de gasto em BRL, associado a "
              + "categorias ativas do próprio usuário. A resposta traz o período de referência "
              + "calculado na data atual do fuso do usuário, com o consumo desse período apurado "
              + "a partir das despesas das categorias selecionadas e de suas descendentes.")
  @APIResponseSchema(
      value = OrcamentoResponse.class,
      responseCode = "201",
      responseDescription = "Orçamento criado com sucesso.")
  @APIResponse(
      responseCode = "400",
      description =
          "Dados inválidos, como nome vazio, limite não positivo ou meses fora de 1 a 12.")
  @APIResponse(
      responseCode = "404",
      description = "Categoria inexistente, alheia ou inativa, ou usuário não encontrado.")
  @APIResponse(
      responseCode = "422",
      description = "Regra de negócio violada, por exemplo nome de orçamento duplicado.")
  RestResponse<OrcamentoResponse> cadastrar(
      @Valid @RequestBody(
              description = "Dados do orçamento.",
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON,
                      schema = @Schema(implementation = CadastrarOrcamentoRequest.class),
                      examples =
                          @ExampleObject(
                              name = "orcamentoMensal",
                              value =
                                  "{\"nome\":\"Jantares fora\",\"valorLimite\":500.00,"
                                      + "\"mesesPorPeriodo\":1,\"mesInicial\":\"2026-01\","
                                      + "\"categoriaIds\":[\"00000000-0000-0000-0000-000000000002\"]}")))
          CadastrarOrcamentoRequest request);

  @GET
  @Tag(name = "Orçamentos")
  @Operation(
      operationId = "listarOrcamentos",
      summary = "Lista os orçamentos",
      description =
          "Retorna somente os orçamentos do usuário autenticado, ordenados por nome, cada um com "
              + "o período de referência e o consumo desse período. O período de referência é o "
              + "que contém o mês informado em `mes`; sem `mes`, é o mês atual no fuso do usuário. "
              + "Orçamento que ainda não começou no mês informado devolve o primeiro período.")
  @APIResponse(
      responseCode = "200",
      description = "Orçamentos consultados com sucesso.",
      content =
          @Content(
              mediaType = MediaType.APPLICATION_JSON,
              schema = @Schema(type = SchemaType.ARRAY, implementation = OrcamentoResponse.class)))
  @APIResponse(
      responseCode = "400",
      description = "Parâmetro inválido: `mes` fora do formato AAAA-MM.")
  @APIResponse(responseCode = "401", description = "Usuário não autenticado.")
  List<OrcamentoResponse> listar(
      @QueryParam("mes")
          @Parameter(
              name = "mes",
              in = ParameterIn.QUERY,
              description =
                  "Mês de referência no formato AAAA-MM. Padrão: mês atual no fuso do usuário.",
              schema =
                  @Schema(
                      type = SchemaType.STRING,
                      pattern = "^" + FormatoAnoMes.REGEX + "$",
                      examples = {"\"2026-03\""}))
          String mes);

  @GET
  @Path("/{orcamentoId}")
  @Tag(name = "Orçamentos")
  @Operation(
      operationId = "consultarOrcamento",
      summary = "Consulta um orçamento",
      description =
          "Retorna um orçamento do usuário autenticado com o período de referência e o consumo "
              + "desse período. Orçamento de outro usuário é tratado como recurso não encontrado.")
  @APIResponseSchema(
      value = OrcamentoResponse.class,
      responseCode = "200",
      responseDescription = "Orçamento consultado com sucesso.")
  @APIResponse(responseCode = "404", description = "Orçamento não encontrado.")
  OrcamentoResponse consultar(
      @PathParam("orcamentoId")
          @Parameter(
              name = "orcamentoId",
              in = ParameterIn.PATH,
              description = "Identificador do orçamento.",
              required = true,
              schema = @Schema(implementation = UUID.class))
          UUID orcamentoId);

  @GET
  @Path("/{orcamentoId}/periodos")
  @Tag(name = "Orçamentos")
  @Operation(
      operationId = "consultarPeriodosOrcamento",
      summary = "Consulta o histórico de períodos de um orçamento",
      description =
          "Retorna o período que contém o mês informado em `ate` e os `quantidade - 1` anteriores,"
              + " em ordem cronológica. Não há períodos antes do mês inicial do orçamento; quando"
              + " `ate` é anterior a ele, a lista é vazia. Cada período traz o consumo calculado"
              + " com a definição atual do orçamento, de modo que editar limite, periodicidade, mês"
              + " inicial ou categorias recalcula todo o histórico. Orçamento de outro usuário é"
              + " tratado como recurso não encontrado.")
  @APIResponse(
      responseCode = "200",
      description = "Períodos consultados com sucesso.",
      content =
          @Content(
              mediaType = MediaType.APPLICATION_JSON,
              schema =
                  @Schema(
                      type = SchemaType.ARRAY,
                      implementation = PeriodoOrcamentoResponse.class)))
  @APIResponse(
      responseCode = "400",
      description =
          "Parâmetro inválido: `ate` fora do formato AAAA-MM ou `quantidade` fora de 1 a 12.")
  @APIResponse(responseCode = "404", description = "Orçamento não encontrado.")
  List<PeriodoOrcamentoResponse> consultarPeriodos(
      @PathParam("orcamentoId")
          @Parameter(
              name = "orcamentoId",
              in = ParameterIn.PATH,
              description = "Identificador do orçamento.",
              required = true,
              schema = @Schema(implementation = UUID.class))
          UUID orcamentoId,
      @QueryParam("ate")
          @Parameter(
              name = "ate",
              in = ParameterIn.QUERY,
              description =
                  "Mês final do histórico no formato AAAA-MM. Padrão: mês atual no fuso do"
                      + " usuário.",
              schema =
                  @Schema(
                      type = SchemaType.STRING,
                      pattern = "^" + FormatoAnoMes.REGEX + "$",
                      examples = {"\"2026-03\""}))
          String ate,
      @QueryParam("quantidade")
          @Parameter(
              name = "quantidade",
              in = ParameterIn.QUERY,
              description = "Quantidade de períodos, de 1 a 12. Padrão: 6.",
              schema =
                  @Schema(
                      type = SchemaType.INTEGER,
                      minimum = "1",
                      maximum = "12",
                      defaultValue = "6",
                      examples = {"6"}))
          String quantidade);

  @PUT
  @Path("/{orcamentoId}")
  @Tag(name = "Orçamentos")
  @Operation(
      operationId = "editarOrcamento",
      summary = "Edita um orçamento",
      description =
          "Substitui todos os dados do orçamento do usuário autenticado: nome, limite, meses por"
              + " período, mês inicial e categorias. Uma categoria nova exige categoria ativa; uma"
              + " categoria já associada pode permanecer mesmo que tenha sido inativada. Alterar"
              + " limite, periodicidade, mês inicial ou categorias recalcula todo o histórico, pois"
              + " o consumo é apurado sob demanda. Orçamento de outro usuário é tratado como"
              + " recurso não encontrado.")
  @APIResponseSchema(
      value = OrcamentoResponse.class,
      responseCode = "200",
      responseDescription = "Orçamento atualizado com sucesso.")
  @APIResponse(
      responseCode = "400",
      description =
          "Dados inválidos, como nome vazio, limite não positivo ou meses fora de 1 a 12.")
  @APIResponse(
      responseCode = "404",
      description = "Orçamento não encontrado, ou categoria nova inexistente, alheia ou inativa.")
  @APIResponse(
      responseCode = "422",
      description = "Regra de negócio violada, por exemplo nome de orçamento duplicado.")
  OrcamentoResponse editar(
      @PathParam("orcamentoId")
          @Parameter(
              name = "orcamentoId",
              in = ParameterIn.PATH,
              description = "Identificador do orçamento.",
              required = true,
              schema = @Schema(implementation = UUID.class))
          UUID orcamentoId,
      @Valid @RequestBody(
              description = "Novos dados do orçamento.",
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_JSON,
                      schema = @Schema(implementation = EditarOrcamentoRequest.class)))
          EditarOrcamentoRequest request);

  @DELETE
  @Path("/{orcamentoId}")
  @Tag(name = "Orçamentos")
  @Operation(
      operationId = "excluirOrcamento",
      summary = "Exclui um orçamento",
      description =
          "Remove o orçamento do usuário autenticado e suas associações com categorias. "
              + "Transações não são alteradas. Orçamento de outro usuário é tratado como recurso "
              + "não encontrado.")
  @APIResponse(responseCode = "204", description = "Orçamento excluído com sucesso.")
  @APIResponse(responseCode = "404", description = "Orçamento não encontrado.")
  RestResponse<Void> excluir(
      @PathParam("orcamentoId")
          @Parameter(
              name = "orcamentoId",
              in = ParameterIn.PATH,
              description = "Identificador do orçamento.",
              required = true,
              schema = @Schema(implementation = UUID.class))
          UUID orcamentoId);
}
