package com.urbanmove.datalake.curate.domain.rules;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import java.time.Duration;
import java.time.Instant;

public record RebuildThreshold(long minNewEvents, Duration maxAge) {

  public boolean isReachedBy(long trustedEvents, CurationRun last, Instant now) {
    long newEvents = trustedEvents - last.sourceEvents();
    return newEvents != 0 && (areMany(newEvents) || isOld(last, now));
  }

  private boolean areMany(long newEvents) {
    return newEvents >= minNewEvents;
  }

  private boolean isOld(CurationRun last, Instant now) {
    return !last.startedAt().plus(maxAge).isAfter(now);
  }
}
