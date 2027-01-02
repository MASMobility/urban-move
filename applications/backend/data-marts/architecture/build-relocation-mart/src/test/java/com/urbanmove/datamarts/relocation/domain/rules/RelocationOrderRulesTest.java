package com.urbanmove.datamarts.relocation.domain.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.relocation.domain.model.RelocationOrderStatus;
import com.urbanmove.datamarts.relocation.domain.model.RelocationProgress;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RelocationOrderRulesTest {

  private static final Optional<Instant> NEVER = Optional.empty();
  private static final Optional<Instant> CREATED = at("13:00");

  @Test
  void anOrderThatNobodyHasTakenIsPending() {
    RelocationProgress progress = progress(Optional.empty(), NEVER, NEVER, NEVER);

    assertEquals(RelocationOrderStatus.PENDING, RelocationOrderRules.status(progress));
    assertEquals(NEVER, RelocationOrderRules.closedAt(progress));
    assertEquals(Optional.empty(), RelocationOrderRules.minutesUntilStarted(progress));
  }

  @Test
  void aStartedOrderSaysHowLateItBegan() {
    RelocationProgress progress =
        progress(Optional.of(RelocationOrderStatus.IN_PROGRESS), at("13:10"), NEVER, NEVER);

    assertEquals(RelocationOrderStatus.IN_PROGRESS, RelocationOrderRules.status(progress));
    assertEquals(Optional.of(10L), RelocationOrderRules.minutesUntilStarted(progress));
    assertEquals(Optional.empty(), RelocationOrderRules.minutesMoving(progress));
  }

  @Test
  void anOrderIsCompletedWhenTheVehiclesArrive() {
    RelocationProgress progress =
        progress(
            Optional.of(RelocationOrderStatus.IN_PROGRESS), at("13:10"), NEVER, at("13:40"));

    assertEquals(RelocationOrderStatus.COMPLETED, RelocationOrderRules.status(progress));
    assertEquals(at("13:40"), RelocationOrderRules.closedAt(progress));
    assertEquals(Optional.of(30L), RelocationOrderRules.minutesMoving(progress));
  }

  @Test
  void aCancelledOrderClosesWithoutTimeMoving() {
    RelocationProgress progress =
        progress(Optional.of(RelocationOrderStatus.CANCELLED), at("13:10"), at("13:20"), NEVER);

    assertEquals(RelocationOrderStatus.CANCELLED, RelocationOrderRules.status(progress));
    assertEquals(at("13:20"), RelocationOrderRules.closedAt(progress));
    assertEquals(Optional.empty(), RelocationOrderRules.minutesMoving(progress));
  }

  private static RelocationProgress progress(
      Optional<RelocationOrderStatus> lastUpdate,
      Optional<Instant> startedAt,
      Optional<Instant> cancelledAt,
      Optional<Instant> completedAt) {
    return new RelocationProgress(
        lastUpdate, CREATED, NEVER, startedAt, cancelledAt, completedAt);
  }

  private static Optional<Instant> at(String time) {
    return Optional.of(Instant.parse("2026-12-13T%s:00Z".formatted(time)));
  }
}
