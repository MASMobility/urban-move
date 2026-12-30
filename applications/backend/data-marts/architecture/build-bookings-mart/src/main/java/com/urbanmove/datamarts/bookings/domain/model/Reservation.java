package com.urbanmove.datamarts.bookings.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

public record Reservation(
    String reservationId,
    String userId,
    String vehicleId,
    String zoneId,
    Instant reservedAt,
    Instant expiresAt,
    ReservationMilestones milestones,
    Optional<String> cancelReason) {

  public LocalDate day() {
    return LocalDate.ofInstant(reservedAt, ZoneOffset.UTC);
  }

  public ReservationStatus status() {
    return milestones.status();
  }
}
