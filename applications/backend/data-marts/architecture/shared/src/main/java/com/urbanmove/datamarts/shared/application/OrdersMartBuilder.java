package com.urbanmove.datamarts.shared.application;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.datamarts.shared.ports.out.MartTableCatalog;
import com.urbanmove.datamarts.shared.ports.out.MartTableWriter;
import com.urbanmove.shared.domain.model.RunName;
import com.urbanmove.shared.domain.rules.RunRetention;
import com.urbanmove.shared.ports.out.ObjectStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

public record OrdersMartBuilder(
    List<MartTable> tables,
    MartTableWriter writer,
    MartTableCatalog catalog,
    ObjectStore files,
    RunRetention retention,
    Clock clock)
    implements MartBuilder {

  @Override
  public void build(List<LocalDate> changedDays) {
    Instant run = clock.instant().truncatedTo(ChronoUnit.MILLIS);
    tables.forEach(table -> rebuild(table, run));
  }

  private void rebuild(MartTable table, Instant run) {
    writer.write(table, run);
    catalog.publish(table, run);
    deleteReplacedRuns(table, run);
  }

  private void deleteReplacedRuns(MartTable table, Instant shown) {
    NavigableMap<Instant, List<String>> filesByRun = filesByRun(table);
    Stream<Instant> unused =
        retention.unusedRuns(filesByRun.navigableKeySet(), Optional.of(shown), shown);
    files.delete(unused.map(filesByRun::get).flatMap(List::stream).toList());
  }

  private NavigableMap<Instant, List<String>> filesByRun(MartTable table) {
    return files.list(table.folder()).stream()
        .collect(groupingBy(RunName::startOf, TreeMap::new, toList()));
  }
}
