package com.urbanmove.datalake.curate.adapters.out;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import com.urbanmove.datalake.curate.ports.out.CuratedCatalog;
import com.urbanmove.shared.adapters.out.GluePartitionedTable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

public record GlueCuratedCatalog(GluePartitionedTable table, LakeAddress lake)
    implements CuratedCatalog {

  private static final String SOURCE_EVENTS = "source_events";
  private static final String STARTED_AT = "started_at";

  @Override
  public Optional<CurationRun> find(LocalDate day) {
    return table.parametersOf(day.toString()).map(GlueCuratedCatalog::toRun);
  }

  @Override
  public void publish(LocalDate day, CurationRun run) {
    table.publish(day.toString(), lake.of(day, run), parametersOf(run));
  }

  private static CurationRun toRun(Map<String, String> parameters) {
    return new CurationRun(
        Long.parseLong(parameters.get(SOURCE_EVENTS)), Instant.parse(parameters.get(STARTED_AT)));
  }

  private static Map<String, String> parametersOf(CurationRun run) {
    return Map.of(
        SOURCE_EVENTS, Long.toString(run.sourceEvents()),
        STARTED_AT, run.startedAt().toString());
  }
}
