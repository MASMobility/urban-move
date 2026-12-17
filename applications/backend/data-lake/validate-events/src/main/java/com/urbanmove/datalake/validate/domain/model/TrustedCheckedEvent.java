package com.urbanmove.datalake.validate.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

public record TrustedCheckedEvent(
    String eventId,
    String eventType,
    int schemaVersion,
    Instant occurredAt,
    Instant arrivedAt,
    String producer,
    String correlationId,
    String causationId,
    String data)
    implements CheckedEvent {

  public LocalDate day() {
    return LocalDate.ofInstant(occurredAt, ZoneOffset.UTC);
  }

  public RejectedCheckedEvent rejectedFor(String problem, String line) {
    return new RejectedCheckedEvent(eventId, correlationId, List.of(problem), line);
  }
}
