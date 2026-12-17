package com.urbanmove.datalake.curate.application;

import com.urbanmove.datalake.curate.domain.rules.RebuildThreshold;
import com.urbanmove.datalake.curate.ports.out.CuratedCatalog;
import java.time.Clock;
import java.time.LocalDate;

public record TrafficOrTimeRebuildPolicy(
    TrustedEventCounter trusted, CuratedCatalog catalog, RebuildThreshold threshold, Clock clock)
    implements RebuildPolicy {

  @Override
  public boolean isDue(LocalDate day) {
    long trustedEvents = trusted.countEventsOf(day);
    return catalog.find(day)
        .map(last -> threshold.isReachedBy(trustedEvents, last, clock.instant()))
        .orElse(trustedEvents > 0);
  }
}
