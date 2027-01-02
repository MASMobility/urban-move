package com.urbanmove.shared.adapters.out;

import com.urbanmove.shared.domain.model.DomainEvent;

record EventMetadata(
    String eventId,
    String eventType,
    int schemaVersion,
    String occurredAt,
    String producer,
    String correlationId,
    String causationId) {

  private static final int SCHEMA_VERSION = 1;

  static EventMetadata of(DomainEvent event, EventProducer producer) {
    return new EventMetadata(
        event.id(),
        event.type(),
        SCHEMA_VERSION,
        event.occurredAt().toString(),
        producer.name(),
        event.correlationId(),
        event.causationId().orElse(null));
  }
}
