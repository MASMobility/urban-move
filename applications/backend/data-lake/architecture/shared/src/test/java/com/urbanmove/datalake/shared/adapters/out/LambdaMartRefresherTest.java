package com.urbanmove.datalake.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.shared.RecordingActivityLog;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import software.amazon.awssdk.services.lambda.model.ResourceNotFoundException;

class LambdaMartRefresherTest {

  private static final List<LocalDate> DAYS =
      List.of(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 13));

  private final FakeLambdaClient lambda = new FakeLambdaClient();
  private final RecordingActivityLog log = new RecordingActivityLog();

  @Test
  void startsEveryBuilderWithTheDaysThatChangedAndDoesNotWaitForThem() {
    refresher("build-fleet-mart:live", "build-zones-mart:live").refresh(DAYS);

    assertEquals(List.of("build-fleet-mart:live", "build-zones-mart:live"), lambda.started());
    assertEquals(InvocationType.EVENT, lambda.requests.getFirst().invocationType());
    assertEquals(
        "{\"days\":[\"2026-12-12\",\"2026-12-13\"]}",
        lambda.requests.getFirst().payload().asUtf8String());
  }

  @Test
  void aBuilderThatIsNotDeployedDoesNotStopTheOthers() {
    refresher("missing:live", "build-zones-mart:live").refresh(DAYS);

    assertEquals(List.of("build-zones-mart:live"), lambda.started());
    assertEquals(1, log.warnings.size());
  }

  @Test
  void aBuilderThatCannotBeStartedIsReportedAfterStartingTheOthers() {
    assertThrows(
        IllegalStateException.class,
        () -> refresher("broken:live", "build-zones-mart:live").refresh(DAYS));

    assertEquals(List.of("build-zones-mart:live"), lambda.started());
  }

  private LambdaMartRefresher refresher(String... builders) {
    return new LambdaMartRefresher(lambda, List.of(builders), log);
  }

  private static final class FakeLambdaClient implements LambdaClient {
    final List<InvokeRequest> requests = new ArrayList<>();

    @Override
    public InvokeResponse invoke(InvokeRequest request) {
      switch (request.functionName()) {
        case "missing:live" -> throw ResourceNotFoundException.builder().message("missing").build();
        case "broken:live" -> throw new IllegalStateException("Lambda is not available");
        default -> requests.add(request);
      }
      return InvokeResponse.builder().build();
    }

    List<String> started() {
      return requests.stream().map(InvokeRequest::functionName).toList();
    }

    @Override
    public String serviceName() {
      return "lambda";
    }

    @Override
    public void close() {}
  }
}
