package com.urbanmove.datamarts.bookings.domain.model;

import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

public record ReservationMilestones(
    Optional<Instant> confirmedAt,
    Optional<Instant> rideStartedAt,
    Optional<Instant> cancelledAt,
    Optional<Instant> expiredAt) {

  public ReservationStatus status() {
    return Stream.of(
            reached(rideStartedAt, ReservationStatus.CONVERTED),
            reached(cancelledAt, ReservationStatus.CANCELLED),
            reached(expiredAt, ReservationStatus.EXPIRED),
            reached(confirmedAt, ReservationStatus.ACTIVE))
        .flatMap(Optional::stream)
        .findFirst()
        .orElse(ReservationStatus.PENDING);
  }

  public Optional<Instant> endedAt() {
    return rideStartedAt.or(() -> cancelledAt).or(() -> expiredAt);
  }

  private static Optional<ReservationStatus> reached(
      Optional<Instant> moment, ReservationStatus status) {
    return moment.map(any -> status);
  }
}
