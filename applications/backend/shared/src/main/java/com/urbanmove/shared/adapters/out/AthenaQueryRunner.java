package com.urbanmove.shared.adapters.out;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Stream;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.athena.model.QueryExecutionState;
import software.amazon.awssdk.services.athena.model.QueryExecutionStatus;

public record AthenaQueryRunner(AthenaClient athena, String workgroup, Duration pollInterval) {

  private static final Set<QueryExecutionState> UNFINISHED =
      Set.of(QueryExecutionState.QUEUED, QueryExecutionState.RUNNING);

  public String runToCompletion(String sql) {
    String queryId = start(sql);
    requireSuccess(queryId, waitForEndOf(queryId));
    return queryId;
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
    ThreadPause.hold(pollInterval);
    return statusOf(queryId);
  }

  private QueryExecutionStatus statusOf(String queryId) {
    return athena
        .getQueryExecution(request -> request.queryExecutionId(queryId))
        .queryExecution()
        .status();
  }

  private static void requireSuccess(String queryId, QueryExecutionStatus end) {
    if (end.state() != QueryExecutionState.SUCCEEDED) {
      throw new IllegalStateException(
          "Athena query %s ended as %s: %s"
              .formatted(queryId, end.stateAsString(), end.stateChangeReason()));
    }
  }
}
