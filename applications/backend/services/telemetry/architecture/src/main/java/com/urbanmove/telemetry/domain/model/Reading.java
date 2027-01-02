package com.urbanmove.telemetry.domain.model;

import com.urbanmove.shared.domain.model.DeterministicId;
import com.urbanmove.shared.domain.model.DomainEvent;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public record Reading(
    String vehicleId,
    Instant recordedAt,
    Location location,
    int batteryLevel,
    Optional<Double> speedKmh,
    Optional<Double> odometerKm,
    List<String> faultCodes) {

  public Reading {
    if (batteryLevel < 0 || batteryLevel > 100) {
      throw new IllegalArgumentException("Impossible battery level: " + batteryLevel);
    }
  }

  public String id() {
    return DeterministicId.of("reading/%s/%s".formatted(vehicleId, recordedAt));
  }

  public DomainEvent reported() {
    return new DomainEvent(
        id(), "TelemetryReported", recordedAt, id(), Optional.empty(), facts());
  }

  private Map<String, Object> facts() {
    Map<String, Object> facts = new TreeMap<>(alwaysKnown());
    speedKmh.ifPresent(speed -> facts.put("speedKmh", speed));
    odometerKm.ifPresent(distance -> facts.put("odometerKm", distance));
    return facts;
  }

  private Map<String, Object> alwaysKnown() {
    return Map.of(
        "vehicleId", vehicleId,
        "recordedAt", recordedAt.toString(),
        "location", location,
        "batteryLevel", batteryLevel,
        "faultCodes", faultCodes);
  }
}
