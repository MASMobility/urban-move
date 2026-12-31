package com.urbanmove.datamarts.fleet.adapters.out;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.out.BatchSplitter;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import software.amazon.awssdk.services.rdsdata.RdsDataClient;
import software.amazon.awssdk.services.rdsdata.model.RecordsFormatType;

public record AuroraDatabase(RdsDataClient dataApi, AuroraConnection connection) {

  private static final int ROWS_PER_REQUEST = 500;

  void run(String sql) {
    dataApi.executeStatement(
        request ->
            request
                .resourceArn(connection.clusterArn())
                .secretArn(connection.secretArn())
                .database(connection.database())
                .sql(sql));
  }

  Stream<JsonNode> query(String sql, Map<String, Object> parameters) {
    return rowsIn(
        dataApi
            .executeStatement(
                request ->
                    request
                        .resourceArn(connection.clusterArn())
                        .secretArn(connection.secretArn())
                        .database(connection.database())
                        .sql(sql)
                        .parameters(StatementParameters.of(parameters))
                        .formatRecordsAs(RecordsFormatType.JSON))
            .formattedRecords());
  }

  void inTransaction(Consumer<String> statements) {
    String transaction = begin();
    try {
      statements.accept(transaction);
      commit(transaction);
    } catch (RuntimeException failure) {
      rollback(transaction);
      throw failure;
    }
  }

  void runForEach(String sql, List<Map<String, Object>> rows, String transaction) {
    BatchSplitter.split(rows, ROWS_PER_REQUEST)
        .forEach(batch -> runBatch(sql, batch, transaction));
  }

  private void runBatch(String sql, List<Map<String, Object>> rows, String transaction) {
    dataApi.batchExecuteStatement(
        request ->
            request
                .resourceArn(connection.clusterArn())
                .secretArn(connection.secretArn())
                .database(connection.database())
                .transactionId(transaction)
                .sql(sql)
                .parameterSets(rows.stream().map(StatementParameters::of).toList()));
  }

  private String begin() {
    return dataApi
        .beginTransaction(
            request ->
                request
                    .resourceArn(connection.clusterArn())
                    .secretArn(connection.secretArn())
                    .database(connection.database()))
        .transactionId();
  }

  private void commit(String transaction) {
    dataApi.commitTransaction(
        request ->
            request
                .resourceArn(connection.clusterArn())
                .secretArn(connection.secretArn())
                .transactionId(transaction));
  }

  private void rollback(String transaction) {
    dataApi.rollbackTransaction(
        request ->
            request
                .resourceArn(connection.clusterArn())
                .secretArn(connection.secretArn())
                .transactionId(transaction));
  }

  private static Stream<JsonNode> rowsIn(String records) {
    return StreamSupport.stream(JsonDeserializer.read(records).spliterator(), false);
  }
}
