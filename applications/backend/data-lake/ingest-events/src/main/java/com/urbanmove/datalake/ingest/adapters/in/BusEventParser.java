package com.urbanmove.datalake.ingest.adapters.in;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datalake.ingest.domain.model.ArrivedEvent;
import com.urbanmove.datalake.ingest.domain.model.EventPartition;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.in.QueuedMessage;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

final class BusEventParser {

  private BusEventParser() {}

  static ArrivedEvent parse(QueuedMessage message) {
    JsonNode envelope = JsonDeserializer.read(message.body());
    return new ArrivedEvent(message.id(), partitionOf(envelope), onOneLine(message.body()));
  }

  private static EventPartition partitionOf(JsonNode envelope) {
    Instant arrival = Instant.parse(envelope.path("time").asText());
    LocalDate day = LocalDate.ofInstant(arrival, ZoneOffset.UTC);
    return new EventPartition(day, envelope.path("detail-type").asText());
  }

  private static String onOneLine(String json) {
    return json.replaceAll("[\\r\\n]+", " ");
  }
}
