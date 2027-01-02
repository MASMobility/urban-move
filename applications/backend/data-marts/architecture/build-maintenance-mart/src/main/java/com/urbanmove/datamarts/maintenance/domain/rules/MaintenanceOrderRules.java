package com.urbanmove.datamarts.maintenance.domain.rules;

import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceOrderStatus;
import com.urbanmove.datamarts.maintenance.domain.model.MaintenanceProgress;
import com.urbanmove.datamarts.shared.domain.rules.ElapsedMinutes;
import java.time.Instant;
import java.util.Optional;

public final class MaintenanceOrderRules {

  private MaintenanceOrderRules() {}

  public static MaintenanceOrderStatus status(MaintenanceProgress progress) {
    return progress
        .completedAt()
        .map(returnedToService -> MaintenanceOrderStatus.COMPLETED)
        .or(progress::lastUpdate)
        .orElse(MaintenanceOrderStatus.OPEN);
  }

  public static Optional<Instant> closedAt(MaintenanceProgress progress) {
    return progress.completedAt().or(progress::cancelledAt);
  }

  public static Optional<Long> minutesOutOfService(MaintenanceProgress progress) {
    return ElapsedMinutes.between(progress.openedAt(), closedAt(progress));
  }
}
