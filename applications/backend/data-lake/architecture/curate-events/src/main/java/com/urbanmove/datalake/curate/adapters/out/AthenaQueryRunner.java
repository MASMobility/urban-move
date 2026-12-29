package com.urbanmove.datalake.curate.adapters.out;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Stream;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.QueryExecutionState;
import software.amazon.awssdk.services.athena.model.QueryExecutionStatus;

public record AthenaQueryRunner(AthenaClient athena, String workgroup, Duration pollInterval) {

  private static final Set<QueryExecutionState> UNFINISHED =
      Set.of(QueryExecutionState.QUEUED, QueryExecutionState.RUNNING);

  void runToCompletion(String sql) {
    String queryId = start(sql);
    requireSuccess(queryId, waitForEndOf(queryId));
  }

  private String start(String sql) {
    return athena
        .startQueryExecution(request -> request.workGroup(workgroup).queryString(sql))
        .queryExecutionId();
  }

  private QueryExecutionStatus waitForEndOf(String queryId) {
    return Stream.iterate(statusOf(queryId), previous -> statusAfterPause(queryId))
        .dropWhile(status -> UNFINISHED.contains(status.state()))
        .findFirst()
        .orElseThrow();
  }

  private QueryExecutionStatus statusAfterPause(String queryId) {
    pause();
    return statusOf(queryId);
  }

  private QueryExecutionStatus statusOf(String queryId) {
    return athena
        .getQueryExecution(request -> request.queryExecutionId(queryId))
        .queryExecution()
        .status();
  }

  private void pause() {
    try {
      Thread.sleep(pollInterval);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while waiting for Athena", e);
    }
  }

  private static void requireSuccess(String queryId, QueryExecutionStatus end) {
    if (end.state() != QueryExecutionState.SUCCEEDED) {
      throw new IllegalStateException(
          "Athena query %s ended as %s: %s"
              .formatted(queryId, end.stateAsString(), end.stateChangeReason()));
    }
  }
}
