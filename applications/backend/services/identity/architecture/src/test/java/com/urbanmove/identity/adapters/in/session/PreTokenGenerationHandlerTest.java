package com.urbanmove.identity.adapters.in.session;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PreTokenGenerationHandlerTest {

  private static final Map<String, Object> GROUPS =
      Map.of("groupsToOverride", List.of("staff"), "iamRolesToOverride", List.of());
  private static final Map<String, Object> EVENT =
      Map.of(
          "version", "2",
          "userName", "user-1",
          "request", Map.of("groupConfiguration", GROUPS),
          "response", Map.of());

  private final JsonNode answer =
      new ObjectMapper().valueToTree(new PreTokenGenerationHandler().handleRequest(EVENT, null));

  @Test
  void theTokenCannotBeUsedDirectlyInCognito() {
    assertEquals(
        "[\"aws.cognito.signin.user.admin\"]",
        changes().path("accessTokenGeneration").path("scopesToSuppress").toString());
  }

  @Test
  void thePersonKeepsTheirRole() {
    assertEquals(
        "[\"staff\"]", changes().path("groupOverrideDetails").path("groupsToOverride").toString());
  }

  @Test
  void theRestOfTheEventGoesBackToCognitoAsItCame() {
    assertEquals("2", answer.path("version").asText());
    assertEquals("user-1", answer.path("userName").asText());
  }

  private JsonNode changes() {
    return answer.path("response").path("claimsAndScopeOverrideDetails");
  }
}
