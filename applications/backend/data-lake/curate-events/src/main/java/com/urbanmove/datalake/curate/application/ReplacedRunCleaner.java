package com.urbanmove.datalake.curate.application;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import com.urbanmove.datalake.curate.domain.model.CurationRunFolder;
import com.urbanmove.datalake.curate.domain.rules.RunRetention;
import com.urbanmove.datalake.curate.ports.out.CuratedCatalog;
import com.urbanmove.datalake.shared.domain.model.LakeZone;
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
    return files.list(LakeZone.CURATED.dayPrefix(day)).stream()
        .collect(groupingBy(CurationRunFolder::startOf, TreeMap::new, toList()));
  }

  private Optional<Instant> shownRun(LocalDate day) {
    return catalog.find(day).map(CurationRun::startedAt);
  }
}
