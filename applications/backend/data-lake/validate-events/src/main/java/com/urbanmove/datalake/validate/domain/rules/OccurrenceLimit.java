package com.urbanmove.datalake.validate.domain.rules;

import com.urbanmove.datalake.validate.domain.model.TrustedCheckedEvent;
import java.time.Duration;

public record OccurrenceLimit(Duration allowedClockDifference) {

  public boolean isExceededBy(TrustedCheckedEvent event) {
    return event.occurredAt().isAfter(event.arrivedAt().plus(allowedClockDifference));
  }
}
