package com.urbanmove.datamarts.bookings.domain.model;

import java.time.Instant;
import java.util.Optional;

public record ReservationMilestones(
    Optional<Instant> confirmedAt,
    Optional<Instant> rideStartedAt,
    Optional<Instant> cancelledAt,
    Optional<Instant> expiredAt) {}
