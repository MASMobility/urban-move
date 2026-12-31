package com.urbanmove.datamarts.fleet.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.rdsdata.RdsDataClient;
import software.amazon.awssdk.services.rdsdata.model.BatchExecuteStatementRequest;
import software.amazon.awssdk.services.rdsdata.model.BatchExecuteStatementResponse;
import software.amazon.awssdk.services.rdsdata.model.BeginTransactionRequest;
import software.amazon.awssdk.services.rdsdata.model.BeginTransactionResponse;
import software.amazon.awssdk.services.rdsdata.model.CommitTransactionRequest;
import software.amazon.awssdk.services.rdsdata.model.CommitTransactionResponse;
import software.amazon.awssdk.services.rdsdata.model.RollbackTransactionRequest;
import software.amazon.awssdk.services.rdsdata.model.RollbackTransactionResponse;

class AuroraDatabaseTest {

  private final FakeRdsDataClient dataApi = new FakeRdsDataClient();
  private final AuroraDatabase aurora =
      new AuroraDatabase(dataApi, new AuroraConnection("cluster", "secret", "marts"));

  @Test
  void theRowsOfATransactionAreSentInBatchesAndSavedTogether() {
    aurora.inTransaction(transaction -> aurora.runForEach("INSERT", rows(501), transaction));

    assertEquals(List.of("begin", "500 rows", "1 rows", "commit"), dataApi.calls);
  }

  @Test
  void aFailureUndoesTheWholeTransaction() {
    dataApi.failOnRows = 1;

    assertThrows(
        IllegalStateException.class,
        () ->
            aurora.inTransaction(
                transaction -> aurora.runForEach("INSERT", rows(501), transaction)));

    assertEquals(List.of("begin", "500 rows", "rollback"), dataApi.calls);
  }

  private static List<Map<String, Object>> rows(int count) {
    return IntStream.range(0, count).<Map<String, Object>>mapToObj(id -> Map.of("id", id)).toList();
  }

  private static final class FakeRdsDataClient implements RdsDataClient {
    final List<String> calls = new ArrayList<>();
    int failOnRows;

    @Override
    public BeginTransactionResponse beginTransaction(BeginTransactionRequest request) {
      calls.add("begin");
      return BeginTransactionResponse.builder().transactionId("transaction-1").build();
    }

    @Override
    public BatchExecuteStatementResponse batchExecuteStatement(
        BatchExecuteStatementRequest request) {
      assertEquals("transaction-1", request.transactionId());
      if (request.parameterSets().size() == failOnRows) {
        throw new IllegalStateException("Aurora is not available");
      }
      calls.add(request.parameterSets().size() + " rows");
      return BatchExecuteStatementResponse.builder().build();
    }

    @Override
    public CommitTransactionResponse commitTransaction(CommitTransactionRequest request) {
      calls.add("commit");
      return CommitTransactionResponse.builder().build();
    }

    @Override
    public RollbackTransactionResponse rollbackTransaction(RollbackTransactionRequest request) {
      calls.add("rollback");
      return RollbackTransactionResponse.builder().build();
    }

    @Override
    public String serviceName() {
      return "rds-data";
    }

    @Override
    public void close() {}
  }
}
