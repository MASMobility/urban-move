package com.urbanmove.datamarts.rides.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

public record FinishedRide(
    String rideId,
    String fromZoneId,
    String toZoneId,
    String vehicleId,
    String userId,
    Instant startedAt,
    Instant finishedAt,
    BigDecimal durationMin,
    long costCents,
    Optional<BigDecimal> distanceKm) {

  public LocalDate day() {
    return LocalDate.ofInstant(finishedAt, ZoneOffset.UTC);
  }
}
