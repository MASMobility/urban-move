package com.urbanmove.shared;

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse.BatchItemFailure;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.amazonaws.services.lambda.runtime.events.SQSEvent.SQSMessage;
import java.util.List;
import java.util.stream.IntStream;

public final class SampleSqsEvent {

  private SampleSqsEvent() {}

  public static SQSEvent of(String... bodies) {
    return of(
        IntStream.range(0, bodies.length)
            .mapToObj(number -> message("message-" + number, bodies[number]))
            .toList());
  }

  public static SQSEvent of(List<SQSMessage> messages) {
    SQSEvent batch = new SQSEvent();
    batch.setRecords(messages);
    return batch;
  }

  public static SQSMessage message(String id, String body) {
    SQSMessage message = new SQSMessage();
    message.setMessageId(id);
    message.setBody(body);
    return message;
  }

  public static List<String> failedIds(SQSBatchResponse response) {
    return response.getBatchItemFailures().stream()
        .map(BatchItemFailure::getItemIdentifier)
        .toList();
  }
}
