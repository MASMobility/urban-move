package com.urbanmove.datamarts.shared.domain.rules;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

public final class ElapsedMinutes {

  private ElapsedMinutes() {}

  public static Optional<Long> between(Optional<Instant> start, Optional<Instant> end) {
    return start.flatMap(from -> end.map(to -> Duration.between(from, to).toMinutes()));
  }
}
