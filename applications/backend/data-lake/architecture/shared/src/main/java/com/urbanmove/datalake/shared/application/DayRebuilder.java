package com.urbanmove.datalake.shared.application;

import com.urbanmove.datalake.shared.domain.model.CurationRun;
import com.urbanmove.datalake.shared.ports.out.CuratedCatalog;
import com.urbanmove.datalake.shared.ports.out.CuratedDayWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record DayRebuilder(
    TrustedEventCounter trusted, CuratedDayWriter writer, CuratedCatalog catalog, Clock clock) {

  public LocalDate rebuild(LocalDate day) {
    CurationRun run = nextRunOf(day);
    writer.write(day, run);
    catalog.publish(day, run);
    return day;
  }

  private CurationRun nextRunOf(LocalDate day) {
    Instant start = clock.instant().truncatedTo(ChronoUnit.MILLIS);
    return new CurationRun(trusted.countEventsOf(day), start);
  }
}
