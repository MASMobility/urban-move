package com.urbanmove.telemetry.adapters.in;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.telemetry.domain.model.Location;
import com.urbanmove.telemetry.domain.model.Reading;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

final class ReadingDeserializer {

  private ReadingDeserializer() {}

  static Reading read(JsonNode reading) {
    return new Reading(
        reading.required("vehicleId").asText(),
        OffsetDateTime.parse(reading.required("timestamp").asText()).toInstant(),
        locationIn(reading.required("location")),
        number(reading, "batteryLevel").intValue(),
        optionalNumber(reading, "speedKmh"),
        optionalNumber(reading, "odometerKm"),
        textsIn(reading.path("faultCodes")));
  }

  private static Location locationIn(JsonNode location) {
    return new Location(number(location, "lat"), number(location, "lng"));
  }

  private static Double number(JsonNode parent, String field) {
    return optionalNumber(parent, field)
        .orElseThrow(() -> new IllegalArgumentException(field + " is not a number"));
  }

  private static Optional<Double> optionalNumber(JsonNode parent, String field) {
    return Optional.of(parent.path(field)).filter(JsonNode::isNumber).map(JsonNode::asDouble);
  }

  private static List<String> textsIn(JsonNode list) {
    return list.valueStream().map(JsonNode::asText).toList();
  }
}
