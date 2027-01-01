package com.urbanmove.identity.adapters.in.session;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PreTokenGenerationHandler
    implements RequestHandler<Map<String, Object>, Map<String, Object>> {

  private static final Map<String, Object> WITHOUT_DIRECT_ACCESS =
      Map.of("scopesToSuppress", List.of("aws.cognito.signin.user.admin"));

  @Override
  public Map<String, Object> handleRequest(Map<String, Object> event, Context context) {
    Map<String, Object> answer = new HashMap<>(event);
    answer.put("response", Map.of("claimsAndScopeOverrideDetails", tokenChanges(event)));
    return answer;
  }

  private static Map<String, Object> tokenChanges(Map<String, Object> event) {
    return Map.of(
        "accessTokenGeneration", WITHOUT_DIRECT_ACCESS, "groupOverrideDetails", groupsIn(event));
  }

  private static Object groupsIn(Map<String, Object> event) {
    return ((Map<?, ?>) event.get("request")).get("groupConfiguration");
  }
}
