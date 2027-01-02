package com.urbanmove.shared;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.ResourceReader;
import java.util.Map;
import java.util.stream.Stream;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;

public final class EventContract {

  private static final String CONTRACT = ResourceReader.read("/contracts/events.schema.json");
  private static final String ID = JsonDeserializer.read(CONTRACT).path("$id").asText();
  private static final SchemaRegistry REGISTRY =
      SchemaRegistry.withDefaultDialect(
          SpecificationVersion.DRAFT_2020_12,
          registry -> registry.schemas(Map.of(ID, CONTRACT)));

  private EventContract() {}

  public static Stream<String> problemsOf(PutEventsRequestEntry entry) {
    return schemaOf(entry.detailType()).validate(envelopeOf(entry)).stream().map(Error::toString);
  }

  private static Schema schemaOf(String type) {
    return REGISTRY.getSchema(SchemaLocation.of(ID + "#/$defs/" + type));
  }

  private static JsonNode envelopeOf(PutEventsRequestEntry entry) {
    return JsonDeserializer.read(
        """
        {"version":"0","id":"bus-1","detail-type":"%s","source":"%s",\
        "time":"2026-12-31T10:00:01Z","detail":%s}"""
            .formatted(entry.detailType(), entry.source(), entry.detail()));
  }
}
