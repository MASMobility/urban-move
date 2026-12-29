package com.urbanmove.datalake.validate.adapters.out;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datalake.validate.domain.model.RejectedCheckedEvent;
import com.urbanmove.datalake.validate.domain.model.TrustedCheckedEvent;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

final class CheckedEventParser {

  private CheckedEventParser() {}

  static TrustedCheckedEvent trusted(JsonNode validEvent) {
    JsonNode metadata = metadataOf(validEvent);
    return new TrustedCheckedEvent(
        metadata.path("eventId").asText(),
        metadata.path("eventType").asText(),
        metadata.path("schemaVersion").asInt(),
        instantOf(metadata.path("occurredAt")),
        instantOf(validEvent.path("time")),
        metadata.path("producer").asText(),
        metadata.path("correlationId").asText(),
        metadata.path("causationId").asText(null),
        validEvent.path("detail").path("data").toString());
  }

  static RejectedCheckedEvent rejected(String line, JsonNode event, List<String> problems) {
    JsonNode metadata = metadataOf(event);
    return new RejectedCheckedEvent(
        metadata.path("eventId").asText(),
        metadata.path("correlationId").asText(),
        problems,
        line);
  }

  private static JsonNode metadataOf(JsonNode event) {
    return event.path("detail").path("metadata");
  }

  private static Instant instantOf(JsonNode time) {
    return OffsetDateTime.parse(time.asText()).toInstant();
  }
}
