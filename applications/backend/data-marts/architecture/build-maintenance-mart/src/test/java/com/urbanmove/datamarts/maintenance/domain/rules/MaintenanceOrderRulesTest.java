package com.urbanmove.datamarts.maintenance.domain.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceOrderStatus;
import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceProgress;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MaintenanceOrderRulesTest {

  private static final Optional<Instant> NEVER = Optional.empty();
  private static final Optional<Instant> OPENED = at("10:00");

  @Test
  void anOrderThatNobodyHasTouchedIsOpen() {
    MaintenanceProgress progress = progress(Optional.empty(), NEVER, NEVER);

    assertEquals(MaintenanceOrderStatus.OPEN, MaintenanceOrderRules.status(progress));
    assertEquals(NEVER, MaintenanceOrderRules.closedAt(progress));
    assertEquals(Optional.empty(), MaintenanceOrderRules.minutesOutOfService(progress));
  }

  @Test
  void anOrderHasTheStatusOfItsLastUpdateUntilTheVehicleReturns() {
    Optional<MaintenanceOrderStatus> ready = Optional.of(MaintenanceOrderStatus.READY);

    assertEquals(
        MaintenanceOrderStatus.READY,
        MaintenanceOrderRules.status(progress(ready, NEVER, NEVER)));
    assertEquals(
        MaintenanceOrderStatus.COMPLETED,
        MaintenanceOrderRules.status(progress(ready, NEVER, at("11:30"))));
  }

  @Test
  void theVehicleIsOutOfServiceUntilItReturns() {
    MaintenanceProgress progress = progress(Optional.empty(), NEVER, at("11:30"));

    assertEquals(at("11:30"), MaintenanceOrderRules.closedAt(progress));
    assertEquals(Optional.of(90L), MaintenanceOrderRules.minutesOutOfService(progress));
  }

  @Test
  void aCancelledOrderAlsoCloses() {
    MaintenanceProgress progress =
        progress(Optional.of(MaintenanceOrderStatus.CANCELLED), at("10:20"), NEVER);

    assertEquals(MaintenanceOrderStatus.CANCELLED, MaintenanceOrderRules.status(progress));
    assertEquals(at("10:20"), MaintenanceOrderRules.closedAt(progress));
    assertEquals(Optional.of(20L), MaintenanceOrderRules.minutesOutOfService(progress));
  }

  private static MaintenanceProgress progress(
      Optional<MaintenanceOrderStatus> lastUpdate,
      Optional<Instant> cancelledAt,
      Optional<Instant> completedAt) {
    return new MaintenanceProgress(lastUpdate, OPENED, NEVER, NEVER, cancelledAt, completedAt);
  }

  private static Optional<Instant> at(String time) {
    return Optional.of(Instant.parse("2026-12-13T%s:00Z".formatted(time)));
  }
}
