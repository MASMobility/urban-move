package com.urbanmove.shared.adapters.in;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent.RequestContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.domain.model.RejectedRequestException;
import com.urbanmove.shared.domain.model.RejectionReason;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

public record HttpRequest(
    JsonNode body, Map<String, String> pathParameters, Map<String, String> claims) {

  private static final Pattern GROUP_SEPARATOR = Pattern.compile("[\\[\\]\",\\s]+");

  public static HttpRequest of(APIGatewayV2HTTPEvent event) {
    return new HttpRequest(bodyOf(event), pathParametersOf(event), claimsOf(event));
  }

  public String text(String field) {
    return optionalText(field).orElseThrow(() -> invalid("Missing or empty field: " + field));
  }

  public Optional<String> optionalText(String field) {
    JsonNode value = body.path(field);
    return Optional.of(value.asText()).filter(text -> value.isTextual() && !text.isBlank());
  }

  public String pathParameter(String name) {
    return Optional.ofNullable(pathParameters.get(name))
        .orElseThrow(() -> invalid("Missing path parameter: " + name));
  }

  public String userId() {
    return Optional.ofNullable(claims.get("sub")).orElseThrow(HttpRequest::withoutToken);
  }

  public List<String> roles() {
    String groups = claims.getOrDefault("cognito:groups", "");
    return GROUP_SEPARATOR.splitAsStream(groups).filter(group -> !group.isEmpty()).toList();
  }

  private static JsonNode bodyOf(APIGatewayV2HTTPEvent event) {
    try {
      return JsonDeserializer.read(textOf(event));
    } catch (IllegalArgumentException e) {
      throw invalid("The body is not valid JSON");
    }
  }

  private static String textOf(APIGatewayV2HTTPEvent event) {
    String body = Optional.ofNullable(event.getBody()).orElse("");
    return event.getIsBase64Encoded() ? decoded(body) : body;
  }

  private static String decoded(String body) {
    return new String(Base64.getDecoder().decode(body), StandardCharsets.UTF_8);
  }

  private static Map<String, String> pathParametersOf(APIGatewayV2HTTPEvent event) {
    return Optional.ofNullable(event.getPathParameters()).orElse(Map.of());
  }

  private static Map<String, String> claimsOf(APIGatewayV2HTTPEvent event) {
    return Optional.ofNullable(event.getRequestContext())
        .map(RequestContext::getAuthorizer)
        .map(RequestContext.Authorizer::getJwt)
        .map(RequestContext.Authorizer.JWT::getClaims)
        .orElse(Map.of());
  }

  private static RejectedRequestException invalid(String message) {
    return new RejectedRequestException(RejectionReason.INVALID_INPUT, "INVALID_INPUT", message);
  }

  private static RejectedRequestException withoutToken() {
    return new RejectedRequestException(
        RejectionReason.UNAUTHENTICATED, "UNAUTHENTICATED", "Missing or invalid token");
  }
}
