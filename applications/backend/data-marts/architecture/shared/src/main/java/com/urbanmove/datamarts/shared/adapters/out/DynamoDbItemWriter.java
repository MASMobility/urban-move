package com.urbanmove.datamarts.shared.adapters.out;

import com.urbanmove.shared.adapters.out.BatchSplitter;
import com.urbanmove.shared.adapters.out.ThreadPause;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.WriteRequest;

public record DynamoDbItemWriter(DynamoDbClient dynamoDb, String table, Duration retryPause) {

  private static final int BATCH_SIZE = 25;
  private static final int MAX_ATTEMPTS = 8;

  public void replace(List<DynamoDbItem> items) {
    BatchSplitter.split(items, BATCH_SIZE).forEach(this::writeBatch);
  }

  private void writeBatch(List<DynamoDbItem> items) {
    Stream.iterate(write(Map.of(table, putsOf(items))), this::writeAgain)
        .limit(MAX_ATTEMPTS)
        .filter(Map::isEmpty)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("DynamoDB is still rejecting " + table));
  }

  private Map<String, List<WriteRequest>> writeAgain(Map<String, List<WriteRequest>> rejected) {
    ThreadPause.hold(retryPause);
    return write(rejected);
  }

  private Map<String, List<WriteRequest>> write(Map<String, List<WriteRequest>> puts) {
    return dynamoDb.batchWriteItem(request -> request.requestItems(puts)).unprocessedItems();
  }

  private static List<WriteRequest> putsOf(List<DynamoDbItem> items) {
    return items.stream().map(DynamoDbItemWriter::toPut).toList();
  }

  private static WriteRequest toPut(DynamoDbItem item) {
    return WriteRequest.builder().putRequest(put -> put.item(item.attributes())).build();
  }
}
