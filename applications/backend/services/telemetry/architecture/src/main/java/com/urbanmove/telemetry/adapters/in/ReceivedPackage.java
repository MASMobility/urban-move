package com.urbanmove.telemetry.adapters.in;

import com.urbanmove.shared.adapters.in.QueuedMessage;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;
import com.urbanmove.telemetry.domain.model.Reading;
import java.util.stream.Stream;

record ReceivedPackage(String messageId, BatchOutcome<Reading> outcome) {

  static ReceivedPackage open(QueuedMessage message, ActivityLog log) {
    return new ReceivedPackage(
        message.id(),
        BatchOutcome.ofEach(
            ReadingPackageDeserializer.read(message.body()), ReadingDeserializer::read, log));
  }

  Stream<Reading> readings() {
    return outcome.results().stream();
  }

  boolean isComplete() {
    return outcome.failures().isEmpty();
  }
}
