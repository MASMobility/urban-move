package com.urbanmove.shared.adapters.in;

import static com.urbanmove.shared.SampleHttpEvent.signedIn;
import static com.urbanmove.shared.SampleHttpEvent.withBody;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HttpEndpointTest {

  private final RecordingActivityLog log = new RecordingActivityLog();

  @Test
  void theAnswerIsJson() {
    APIGatewayV2HTTPResponse response = open(HttpEndpointTest::greet, withBody("{\"name\":\"Ana\"}"));

    assertEquals(200, response.getStatusCode());
    assertEquals("{\"hello\":\"Ana\"}", response.getBody());
    assertEquals("application/json", response.getHeaders().get("content-type"));
  }

  @Test
  void aBodyInBase64IsDecoded() {
    byte[] json = "{\"name\":\"Ana\"}".getBytes(StandardCharsets.UTF_8);
    APIGatewayV2HTTPEvent event = withBody(Base64.getEncoder().encodeToString(json));
    event.setIsBase64Encoded(true);

    assertEquals(200, open(HttpEndpointTest::greet, event).getStatusCode());
  }

  @ParameterizedTest
  @ValueSource(strings = {"not json", "{}", "{\"name\":\" \"}", "{\"name\":7}", "", "[]"})
  void aBodyWithoutWhatIsNeededIsABadRequest(String body) {
    assertError(400, "INVALID_INPUT", open(HttpEndpointTest::greet, withBody(body)));
  }

  @Test
  void aRequestWithoutBodyIsABadRequest() {
    assertError(400, "INVALID_INPUT", open(HttpEndpointTest::greet, withBody(null)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"[admin]", "[users admin]", "[users, admin]", "admin", "[\"users\",\"admin\"]"})
  void anyOfTheRolesOfThePersonIsEnough(String groups) {
    assertEquals(204, onlyAdmin(signedIn("user-1", groups, null)).getStatusCode());
  }

  @ParameterizedTest
  @ValueSource(strings = {"[users]", "[]", "", "[administrators]"})
  void anotherRoleIsForbidden(String groups) {
    assertError(403, "ROLE_NOT_ALLOWED", onlyAdmin(signedIn("user-1", groups, null)));
  }

  @Test
  void withoutTokenThereIsNoRole() {
    assertError(403, "ROLE_NOT_ALLOWED", onlyAdmin(withBody(null)));
  }

  @Test
  void aFailureIsLoggedAndItsDetailsStayInside() {
    APIGatewayV2HTTPResponse response =
        open(request -> { throw new IllegalStateException("secret detail"); }, withBody("{}"));

    assertError(500, "INTERNAL_ERROR", response);
    assertFalse(response.getBody().contains("secret detail"));
    assertEquals(1, log.errors.size());
  }

  private APIGatewayV2HTTPResponse open(
      Function<HttpRequest, HttpAnswer> action, APIGatewayV2HTTPEvent event) {
    return handler(Optional.empty(), action).handleRequest(event, null);
  }

  private APIGatewayV2HTTPResponse onlyAdmin(APIGatewayV2HTTPEvent event) {
    return handler(Optional.of(List.of("admin")), request -> HttpAnswer.empty())
        .handleRequest(event, null);
  }

  private HttpEndpoint handler(
      Optional<List<String>> roles, Function<HttpRequest, HttpAnswer> action) {
    return new HttpEndpoint(new HttpAccess(roles, log)) {
      @Override
      protected HttpAnswer answer(HttpRequest request) {
        return action.apply(request);
      }
    };
  }

  private static HttpAnswer greet(HttpRequest request) {
    return HttpAnswer.ok(Map.of("hello", request.text("name")));
  }

  private static void assertError(int status, String code, APIGatewayV2HTTPResponse response) {
    JsonNode body = JsonDeserializer.read(response.getBody());
    assertEquals(status, response.getStatusCode());
    assertEquals(code, body.path("code").asText());
    assertEquals("request-1", body.path("requestId").asText());
  }
}
