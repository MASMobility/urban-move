package com.urbanmove.datamarts.shared.domain.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ElapsedMinutesTest {

  private static final Optional<Instant> TEN = Optional.of(Instant.parse("2026-12-13T10:00:00Z"));

  @Test
  void onlyWholeMinutesCount() {
    Optional<Instant> end = Optional.of(Instant.parse("2026-12-13T10:02:59Z"));

    assertEquals(Optional.of(2L), ElapsedMinutes.between(TEN, end));
  }

  @Test
  void thereIsNoTimeUntilBothMomentsAreKnown() {
    assertEquals(Optional.empty(), ElapsedMinutes.between(TEN, Optional.empty()));
    assertEquals(Optional.empty(), ElapsedMinutes.between(Optional.empty(), TEN));
  }
}
