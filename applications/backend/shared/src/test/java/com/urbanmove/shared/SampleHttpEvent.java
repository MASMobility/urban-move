package com.urbanmove.shared;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent.RequestContext;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent.RequestContext.Authorizer;
import java.util.Map;

public final class SampleHttpEvent {

  private SampleHttpEvent() {}

  public static APIGatewayV2HTTPEvent withBody(String body) {
    return event(body, Map.of(), RequestContext.builder().withRequestId("request-1").build());
  }

  public static APIGatewayV2HTTPEvent signedIn(String userId, String groups, String body) {
    return signedIn(userId, groups, body, Map.of());
  }

  public static APIGatewayV2HTTPEvent signedIn(
      String userId, String groups, String body, Map<String, String> pathParameters) {
    return event(body, pathParameters, contextOf(Map.of("sub", userId, "cognito:groups", groups)));
  }

  private static RequestContext contextOf(Map<String, String> claims) {
    Authorizer.JWT jwt = Authorizer.JWT.builder().withClaims(claims).build();
    return RequestContext.builder()
        .withRequestId("request-1")
        .withAuthorizer(Authorizer.builder().withJwt(jwt).build())
        .build();
  }

  private static APIGatewayV2HTTPEvent event(
      String body, Map<String, String> pathParameters, RequestContext context) {
    return APIGatewayV2HTTPEvent.builder()
        .withBody(body)
        .withPathParameters(pathParameters)
        .withRequestContext(context)
        .build();
  }
}
