package com.urbanmove.datamarts.fleet.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

public record FleetEvent(
    String vehicleId,
    String type,
    Instant occurredAt,
    FleetEventDetails details,
    Optional<VehicleIdentity> purchased) {

  public LocalDate day() {
    return LocalDate.ofInstant(occurredAt, ZoneOffset.UTC);
  }
}
