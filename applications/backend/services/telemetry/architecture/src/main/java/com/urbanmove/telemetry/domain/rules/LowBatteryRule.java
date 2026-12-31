package com.urbanmove.telemetry.domain.rules;

import com.urbanmove.shared.domain.model.DeterministicId;
import com.urbanmove.shared.domain.model.DomainEvent;
import com.urbanmove.telemetry.domain.model.Reading;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

public record LowBatteryRule(int thresholdPct) {

  public Optional<DomainEvent> warningFor(Reading reading) {
    return Optional.of(reading)
        .filter(measured -> measured.batteryLevel() < thresholdPct)
        .map(this::warning);
  }

  private DomainEvent warning(Reading reading) {
    return new DomainEvent(
        oneIdPerHour(reading),
        "VehicleBatteryLow",
        reading.recordedAt(),
        reading.id(),
        Optional.of(reading.id()),
        factsOf(reading));
  }

  private static String oneIdPerHour(Reading reading) {
    return DeterministicId.of(
        "battery-low/%s/%s"
            .formatted(reading.vehicleId(), reading.recordedAt().truncatedTo(ChronoUnit.HOURS)));
  }

  private Map<String, Object> factsOf(Reading reading) {
    return Map.of(
        "vehicleId", reading.vehicleId(),
        "batteryLevel", reading.batteryLevel(),
        "thresholdPct", thresholdPct,
        "location", reading.location());
  }
}
