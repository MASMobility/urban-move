package com.urbanmove.datalake.curate.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;

class LambdaMartRefresherTest {

  @Test
  void startsTheFunctionWithTheDaysThatChangedAndDoesNotWaitForIt() {
    FakeLambda lambda = new FakeLambda();

    new LambdaMartRefresher(lambda, "build-analytics:live")
        .refresh(List.of(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 13)));

    assertEquals("build-analytics:live", lambda.request.functionName());
    assertEquals(InvocationType.EVENT, lambda.request.invocationType());
    assertEquals(
        "{\"days\":[\"2026-12-12\",\"2026-12-13\"]}", lambda.request.payload().asUtf8String());
  }

  private static final class FakeLambda implements LambdaClient {
    InvokeRequest request;

    @Override
    public InvokeResponse invoke(InvokeRequest request) {
      this.request = request;
      return InvokeResponse.builder().build();
    }

    @Override
    public String serviceName() {
      return "lambda";
    }

    @Override
    public void close() {}
  }
}
