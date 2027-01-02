package com.urbanmove.shared.adapters.in;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent.RequestContext;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import java.util.Optional;

public abstract class HttpEndpoint
    implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

  private final HttpAccess access;

  protected HttpEndpoint(HttpAccess access) {
    this.access = access;
  }

  @Override
  public final APIGatewayV2HTTPResponse handleRequest(
      APIGatewayV2HTTPEvent event, Context context) {
    return answerOrError(event).toResponse();
  }

  protected abstract HttpAnswer answer(HttpRequest request);

  private HttpAnswer answerOrError(APIGatewayV2HTTPEvent event) {
    try {
      return answerIfAllowed(HttpRequest.of(event));
    } catch (RejectedRequestException rejection) {
      return HttpAnswer.rejected(rejection, requestIdOf(event));
    } catch (RuntimeException failure) {
      access.log().error("Request %s failed: %s".formatted(requestIdOf(event), failure));
      return HttpAnswer.failed(requestIdOf(event));
    }
  }

  private HttpAnswer answerIfAllowed(HttpRequest request) {
    access.check(request);
    return answer(request);
  }

  private static String requestIdOf(APIGatewayV2HTTPEvent event) {
    return Optional.ofNullable(event.getRequestContext())
        .map(RequestContext::getRequestId)
        .orElse("unknown");
  }
}
