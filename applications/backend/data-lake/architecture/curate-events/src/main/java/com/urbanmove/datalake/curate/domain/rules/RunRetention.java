package com.urbanmove.datalake.curate.domain.rules;

import java.time.Duration;
import java.time.Instant;
import java.util.NavigableSet;
import java.util.Optional;
import java.util.stream.Stream;

public record RunRetention(Duration timeForOpenQueriesToFinish) {

  public Stream<Instant> unusedRuns(
      NavigableSet<Instant> runs, Optional<Instant> shown, Instant now) {
    return runs.stream()
        .filter(run -> !shown.equals(Optional.of(run)))
        .filter(run -> wasReplacedLongAgo(Optional.ofNullable(runs.higher(run)), now));
  }

  private boolean wasReplacedLongAgo(Optional<Instant> nextRun, Instant now) {
    Instant oldestRunInUse = now.minus(timeForOpenQueriesToFinish);
    return nextRun.filter(next -> next.isBefore(oldestRunInUse)).isPresent();
  }
}
