package com.urbanmove.datamarts.integration;

import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.adapters.ResourceReader;
import com.urbanmove.shared.adapters.out.S3ObjectStore;
import java.util.List;
import java.util.Map;
import java.util.UUID;

record SampleLake(S3ObjectStore files) {

  void fill() {
    ResourceReader.read("/two-days.txt").lines().map(line -> line.split(" ", 3)).forEach(this::add);
  }

  private void add(String[] event) {
    String occurredAt = event[0];
    String type = event[1];
    String eventId = UUID.nameUUIDFromBytes(String.join(" ", event).getBytes()).toString();
    files.write(
        "trusted/events/day=%s/event_type=%s/1-%s.json"
            .formatted(occurredAt.substring(0, 10), type, eventId),
        JsonSerializer.writeLines(List.of(columns(eventId, occurredAt, event[2]))));
  }

  private static Map<String, Object> columns(String eventId, String occurredAt, String data) {
    return Map.of(
        "event_id", eventId,
        "schema_version", 1,
        "occurred_at", occurredAt,
        "producer", "integration-test",
        "correlation_id", "flow-1",
        "data", data);
  }
}
