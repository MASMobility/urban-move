package com.urbanmove.datamarts.bookings.domain.rules;

import com.urbanmove.datamarts.bookings.domain.model.ReservationMilestones;
import com.urbanmove.datamarts.bookings.domain.model.ReservationStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

public final class ReservationRules {

  private ReservationRules() {}

  public static ReservationStatus status(ReservationMilestones milestones) {
    return Stream.of(
            reached(milestones.rideStartedAt(), ReservationStatus.CONVERTED),
            reached(milestones.cancelledAt(), ReservationStatus.CANCELLED),
            reached(milestones.expiredAt(), ReservationStatus.EXPIRED),
            reached(milestones.confirmedAt(), ReservationStatus.ACTIVE))
        .flatMap(Optional::stream)
        .findFirst()
        .orElse(ReservationStatus.PENDING);
  }

  public static Optional<Instant> endedAt(ReservationMilestones milestones) {
    return milestones.rideStartedAt().or(milestones::cancelledAt).or(milestones::expiredAt);
  }

  private static Optional<ReservationStatus> reached(
      Optional<Instant> moment, ReservationStatus status) {
    return moment.map(any -> status);
  }
}
