package com.urbanmove.datamarts.shared;

import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItemWriter;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BatchWriteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.BatchWriteItemResponse;
import software.amazon.awssdk.services.dynamodb.model.WriteRequest;

public final class InMemoryDynamoDbClient implements DynamoDbClient {

  public final List<Integer> batchSizes = new ArrayList<>();
  public int callsThatRejectOneItem;
  private final Map<String, List<Map<String, AttributeValue>>> tables = new HashMap<>();

  public DynamoDbItemWriter writerOf(String table) {
    return new DynamoDbItemWriter(this, table, Duration.ZERO);
  }

  public List<Map<String, AttributeValue>> itemsOf(String table) {
    return tables.getOrDefault(table, List.of());
  }

  @Override
  public BatchWriteItemResponse batchWriteItem(BatchWriteItemRequest request) {
    String table = request.requestItems().keySet().iterator().next();
    List<WriteRequest> puts = request.requestItems().get(table);
    int accepted = puts.size() - (callsThatRejectOneItem-- > 0 ? 1 : 0);
    batchSizes.add(puts.size());
    puts.subList(0, accepted).forEach(put -> store(table, put));
    return responseWith(table, puts.subList(accepted, puts.size()));
  }

  private void store(String table, WriteRequest put) {
    tables.computeIfAbsent(table, name -> new ArrayList<>()).add(put.putRequest().item());
  }

  private static BatchWriteItemResponse responseWith(String table, List<WriteRequest> rejected) {
    return BatchWriteItemResponse.builder()
        .unprocessedItems(rejected.isEmpty() ? Map.of() : Map.of(table, rejected))
        .build();
  }

  @Override
  public String serviceName() {
    return "dynamodb";
  }

  @Override
  public void close() {}
}
