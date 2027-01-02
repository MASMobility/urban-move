package com.urbanmove.identity;

import static com.urbanmove.shared.SampleHttpEvent.withBody;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.in.HttpEndpoint;

public final class AnswerAssertions {

  private AnswerAssertions() {}

  public static void assertAnswer(int status, String body, HttpEndpoint handler, String request) {
    APIGatewayV2HTTPResponse response = handler.handleRequest(withBody(request), null);

    assertEquals(status, response.getStatusCode());
    assertEquals(JsonDeserializer.read(body), JsonDeserializer.read(response.getBody()));
  }
}
