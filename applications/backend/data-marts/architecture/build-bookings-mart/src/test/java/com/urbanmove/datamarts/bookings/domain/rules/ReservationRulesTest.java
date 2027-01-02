package com.urbanmove.datamarts.bookings.domain.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.bookings.domain.model.ReservationMilestones;
import com.urbanmove.datamarts.bookings.domain.model.ReservationStatus;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReservationRulesTest {

  private static final Optional<Instant> NEVER = Optional.empty();
  private static final Optional<Instant> CONFIRMED = at("2026-12-13T08:01:00Z");
  private static final Optional<Instant> EXPIRED = at("2026-12-13T08:15:00Z");

  @Test
  void aConfirmedReservationIsActiveUntilItEnds() {
    ReservationMilestones active = new ReservationMilestones(CONFIRMED, NEVER, NEVER, NEVER);
    ReservationMilestones expired = new ReservationMilestones(CONFIRMED, NEVER, NEVER, EXPIRED);

    assertEquals(ReservationStatus.ACTIVE, ReservationRules.status(active));
    assertEquals(NEVER, ReservationRules.endedAt(active));
    assertEquals(ReservationStatus.EXPIRED, ReservationRules.status(expired));
    assertEquals(EXPIRED, ReservationRules.endedAt(expired));
  }

  private static Optional<Instant> at(String instant) {
    return Optional.of(Instant.parse(instant));
  }
}
