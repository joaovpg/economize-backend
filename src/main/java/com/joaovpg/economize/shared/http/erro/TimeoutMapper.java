package com.joaovpg.economize.shared.http.erro;

import io.quarkiverse.httpproblem.HttpProblem;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.net.URI;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;

/**
 * Endpoint que excede {@code TIMEOUT_REQUISICAO_MS} responde 504 TIMEOUT, sem dados financeiros, em
 * vez de deixar a requisição sem limite de tempo.
 */
@Provider
public class TimeoutMapper implements ExceptionMapper<TimeoutException> {
  @Context UriInfo uriInfo;

  @Override
  public Response toResponse(TimeoutException exception) {
    return HttpProblem.builder()
        .withType(URI.create("urn:economize:problem:TIMEOUT"))
        .withTitle("Tempo limite excedido")
        .withStatus(504)
        .withDetail("A requisicao excedeu o tempo limite de processamento")
        .withInstance(uriInfo.getRequestUri())
        .build()
        .toResponse();
  }
}
