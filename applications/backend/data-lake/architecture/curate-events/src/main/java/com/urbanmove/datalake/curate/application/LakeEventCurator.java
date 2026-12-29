package com.urbanmove.datalake.curate.application;

import static java.util.function.Predicate.not;

import com.urbanmove.datalake.curate.domain.model.DayWindow;
import com.urbanmove.datalake.curate.ports.in.EventCurator;
import com.urbanmove.datalake.curate.ports.out.MartRefresher;
import com.urbanmove.shared.application.BatchOutcome;
import com.urbanmove.shared.ports.out.ActivityLog;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public record LakeEventCurator(
    RebuildPolicy policy,
    DayRebuilder rebuilder,
    MartRefresher marts,
    ReplacedRunCleaner cleaner,
    ActivityLog log,
    Clock clock)
    implements EventCurator {

  private static final int RECENT_DAYS = 7;

  @Override
  public List<LocalDate> refreshRecentDays() {
    DayWindow recent = DayWindow.endingOn(LocalDate.now(clock), RECENT_DAYS);
    return curate(recent.days(), this::rebuildIfDue);
  }

  @Override
  public List<LocalDate> rebuild(DayWindow window) {
    return curate(window.days(), day -> Optional.of(rebuilder.rebuild(day)));
  }

  private Optional<LocalDate> rebuildIfDue(LocalDate day) {
    return Optional.of(day).filter(policy::isDue).map(rebuilder::rebuild);
  }

  private List<LocalDate> curate(
      List<LocalDate> days, Function<LocalDate, Optional<LocalDate>> curateDay) {
    BatchOutcome<LocalDate> curated = BatchOutcome.ofEachOptional(days, curateDay, log);
    refreshMarts(curated.results());
    return curated.and(BatchOutcome.ofEachOptional(days, this::clean, log)).resultsOrThrow();
  }

  private void refreshMarts(List<LocalDate> rebuilt) {
    log.info("Days rebuilt: " + rebuilt);
    Optional.of(rebuilt).filter(not(List::isEmpty)).ifPresent(marts::refresh);
  }

  private Optional<LocalDate> clean(LocalDate day) {
    cleaner.deleteReplacedRuns(day);
    return Optional.empty();
  }
}
