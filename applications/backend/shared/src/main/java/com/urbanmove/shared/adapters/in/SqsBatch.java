package com.urbanmove.shared.adapters.in;

import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse.BatchItemFailure;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.amazonaws.services.lambda.runtime.events.SQSEvent.SQSMessage;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public record SqsBatch(List<QueuedMessage> messages) {

  public static SqsBatch of(SQSEvent event) {
    return new SqsBatch(event.getRecords().stream().map(SqsBatch::toMessage).toList());
  }

  public SQSBatchResponse retryAllExcept(List<String> doneIds) {
    return new SQSBatchResponse(
        idsNotIn(Set.copyOf(doneIds)).stream().map(BatchItemFailure::new).toList());
  }

  private List<String> idsNotIn(Set<String> ids) {
    return messages.stream().map(QueuedMessage::id).filter(Predicate.not(ids::contains)).toList();
  }

  private static QueuedMessage toMessage(SQSMessage message) {
    return new QueuedMessage(message.getMessageId(), message.getBody());
  }
}
