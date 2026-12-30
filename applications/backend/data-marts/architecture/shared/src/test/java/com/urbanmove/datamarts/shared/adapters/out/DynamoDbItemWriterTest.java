package com.urbanmove.datamarts.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.datamarts.shared.InMemoryDynamoDbClient;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DynamoDbItemWriterTest {

  private final InMemoryDynamoDbClient dynamoDb = new InMemoryDynamoDbClient();
  private final DynamoDbItemWriter writer = dynamoDb.writerOf("mart");

  @Test
  void itemsAreWrittenInBatchesOfTwentyFive() {
    writer.replace(items(60));

    assertEquals(List.of(25, 25, 10), dynamoDb.batchSizes);
    assertEquals(60, dynamoDb.itemsOf("mart").size());
  }

  @Test
  void onlyTheItemsThatDynamoDbRejectedAreWrittenAgain() {
    dynamoDb.callsThatRejectOneItem = 2;

    writer.replace(items(3));

    assertEquals(List.of(3, 1, 1), dynamoDb.batchSizes);
    assertEquals(3, dynamoDb.itemsOf("mart").size());
  }

  @Test
  void itemsThatAreNeverAcceptedAreAnError() {
    dynamoDb.callsThatRejectOneItem = Integer.MAX_VALUE;

    assertThrows(IllegalStateException.class, () -> writer.replace(items(1)));
  }

  private static List<DynamoDbItem> items(int count) {
    return IntStream.range(0, count).mapToObj(id -> new DynamoDbItem().text("id", id)).toList();
  }
}
