package com.urbanmove.datalake.shared.application;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.domain.model.CurationRun;
import com.urbanmove.datalake.shared.ports.out.CuratedCatalog;
import com.urbanmove.shared.domain.model.RunName;
import com.urbanmove.shared.domain.rules.RunRetention;
import com.urbanmove.shared.ports.out.ObjectLister;
import com.urbanmove.shared.ports.out.ObjectRemover;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

public record ReplacedRunCleaner(
    ObjectLister files,
    ObjectRemover remover,
    CuratedDataset dataset,
    CuratedCatalog catalog,
    RunRetention retention,
    Clock clock) {

  public void deleteReplacedRuns(LocalDate day) {
    NavigableMap<Instant, List<String>> filesByRun = filesByRun(day);
    Stream<Instant> unused =
        retention.unusedRuns(filesByRun.navigableKeySet(), shownRun(day), clock.instant());
    remover.delete(unused.map(filesByRun::get).flatMap(List::stream).toList());
  }

  private NavigableMap<Instant, List<String>> filesByRun(LocalDate day) {
    return files.list(dataset.dayPrefix(day)).stream()
        .collect(groupingBy(RunName::startOf, TreeMap::new, toList()));
  }

  private Optional<Instant> shownRun(LocalDate day) {
    return catalog.find(day).map(CurationRun::startedAt);
  }
}
