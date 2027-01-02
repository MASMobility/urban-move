package com.urbanmove.datamarts.relocation.domain.rules;

import com.urbanmove.datamarts.relocation.domain.model.RelocationOrderStatus;
import com.urbanmove.datamarts.relocation.domain.model.RelocationProgress;
import com.urbanmove.datamarts.shared.domain.rules.ElapsedMinutes;
import java.time.Instant;
import java.util.Optional;

public final class RelocationOrderRules {

  private RelocationOrderRules() {}

  public static RelocationOrderStatus status(RelocationProgress progress) {
    return progress
        .completedAt()
        .map(vehiclesArrived -> RelocationOrderStatus.COMPLETED)
        .or(progress::lastUpdate)
        .orElse(RelocationOrderStatus.PENDING);
  }

  public static Optional<Instant> closedAt(RelocationProgress progress) {
    return progress.completedAt().or(progress::cancelledAt);
  }

  public static Optional<Long> minutesUntilStarted(RelocationProgress progress) {
    return ElapsedMinutes.between(progress.createdAt(), progress.startedAt());
  }

  public static Optional<Long> minutesMoving(RelocationProgress progress) {
    return ElapsedMinutes.between(progress.startedAt(), progress.completedAt());
  }
}
