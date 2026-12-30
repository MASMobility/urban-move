package com.urbanmove.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.GetQueryExecutionRequest;
import software.amazon.awssdk.services.athena.model.GetQueryExecutionResponse;
import software.amazon.awssdk.services.athena.model.QueryExecutionState;
import software.amazon.awssdk.services.athena.model.StartQueryExecutionRequest;
import software.amazon.awssdk.services.athena.model.StartQueryExecutionResponse;

class AthenaQueryRunnerTest {

  private final FakeAthenaClient athena = new FakeAthenaClient();
  private final AthenaQueryRunner runner =
      new AthenaQueryRunner(athena, "lake-workgroup", Duration.ZERO);

  @Test
  void waitsUntilTheQueryFinishes() {
    athena.states.addAll(
        List.of(
            QueryExecutionState.QUEUED,
            QueryExecutionState.RUNNING,
            QueryExecutionState.SUCCEEDED));

    runner.runToCompletion("SELECT 1");

    assertTrue(athena.states.isEmpty());
    assertEquals("SELECT 1", athena.started.queryString());
    assertEquals("lake-workgroup", athena.started.workGroup());
  }

  @ParameterizedTest
  @EnumSource(
      value = QueryExecutionState.class,
      names = {"FAILED", "CANCELLED"})
  void aQueryThatDoesNotSucceedIsAnErrorWithItsReason(QueryExecutionState end) {
    athena.states.add(end);

    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> runner.runToCompletion("SELECT 1"));

    assertTrue(error.getMessage().contains("too much data"), error::getMessage);
  }

  private static final class FakeAthenaClient implements AthenaClient {
    final Deque<QueryExecutionState> states = new ArrayDeque<>();
    StartQueryExecutionRequest started;

    @Override
    public StartQueryExecutionResponse startQueryExecution(StartQueryExecutionRequest request) {
      started = request;
      return StartQueryExecutionResponse.builder().queryExecutionId("query-1").build();
    }

    @Override
    public GetQueryExecutionResponse getQueryExecution(GetQueryExecutionRequest request) {
      QueryExecutionState state = states.remove();
      return GetQueryExecutionResponse.builder()
          .queryExecution(
              query ->
                  query.status(
                      status -> status.state(state).stateChangeReason("too much data")))
          .build();
    }

    @Override
    public String serviceName() {
      return "athena";
    }

    @Override
    public void close() {}
  }
}
