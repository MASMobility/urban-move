package com.urbanmove.telemetry.adapters.in;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.shared.adapters.JsonDeserializer;
import java.util.List;
import java.util.Optional;

final class ReadingPackageDeserializer {

  private ReadingPackageDeserializer() {}

  static List<JsonNode> read(String body) {
    return Optional.of(JsonDeserializer.read(body).path("readings"))
        .filter(readings -> !readings.isEmpty())
        .map(readings -> readings.valueStream().toList())
        .orElseThrow(() -> new IllegalArgumentException("The package has no readings"));
  }
}
