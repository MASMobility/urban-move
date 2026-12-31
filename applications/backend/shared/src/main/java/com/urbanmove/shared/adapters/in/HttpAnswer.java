package com.urbanmove.shared.adapters.in;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import java.util.Map;
import java.util.Optional;

public record HttpAnswer(int status, Optional<Object> body) {

  private static final Map<String, String> JSON = Map.of("content-type", "application/json");
  private static final Map<RejectionReason, Integer> STATUSES =
      Map.of(
          RejectionReason.INVALID_INPUT, 400,
          RejectionReason.UNAUTHENTICATED, 401,
          RejectionReason.FORBIDDEN, 403,
          RejectionReason.NOT_FOUND, 404,
          RejectionReason.CONFLICT, 409,
          RejectionReason.TOO_MANY_REQUESTS, 429);

  public static HttpAnswer ok(Object body) {
    return new HttpAnswer(200, Optional.of(body));
  }

  public static HttpAnswer created(Object body) {
    return new HttpAnswer(201, Optional.of(body));
  }

  public static HttpAnswer empty() {
    return new HttpAnswer(204, Optional.empty());
  }

  static HttpAnswer rejected(RejectedRequestException rejection, String requestId) {
    int status = STATUSES.get(rejection.reason());
    return error(status, rejection.code(), rejection.getMessage(), requestId);
  }

  static HttpAnswer failed(String requestId) {
    return error(500, "INTERNAL_ERROR", "Something failed on our side", requestId);
  }

  APIGatewayV2HTTPResponse toResponse() {
    return APIGatewayV2HTTPResponse.builder()
        .withStatusCode(status)
        .withHeaders(JSON)
        .withBody(body.map(JsonSerializer::write).orElse(""))
        .build();
  }

  private static HttpAnswer error(int status, String code, String message, String requestId) {
    Map<String, String> body = Map.of("code", code, "message", message, "requestId", requestId);
    return new HttpAnswer(status, Optional.of(body));
  }
}
