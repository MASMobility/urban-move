package com.urbanmove.datalake.validate.adapters.out;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.urbanmove.datalake.validate.domain.model.TrustedCheckedEvent;

record TrustedEventRow(
    @JsonProperty("event_id") String eventId,
    @JsonProperty("event_type") String eventType,
    @JsonProperty("schema_version") int schemaVersion,
    @JsonProperty("occurred_at") String occurredAt,
    @JsonProperty("producer") String producer,
    @JsonProperty("correlation_id") String correlationId,
    @JsonProperty("causation_id") String causationId,
    @JsonProperty("data") String data) {

  static TrustedEventRow of(TrustedCheckedEvent event) {
    return new TrustedEventRow(
        event.eventId(),
        event.eventType(),
        event.schemaVersion(),
        event.occurredAt().toString(),
        event.producer(),
        event.correlationId(),
        event.causationId(),
        event.data());
  }
}
