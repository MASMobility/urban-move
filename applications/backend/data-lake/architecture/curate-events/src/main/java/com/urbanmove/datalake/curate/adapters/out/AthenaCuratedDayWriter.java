package com.urbanmove.datalake.curate.adapters.out;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import com.urbanmove.datalake.curate.ports.out.CuratedDayWriter;
import com.urbanmove.shared.adapters.out.AthenaQueryRunner;
import java.time.LocalDate;

public record AthenaCuratedDayWriter(
    AthenaQueryRunner queries, CurateDayQuery query, LakeAddress lake)
    implements CuratedDayWriter {

  @Override
  public void write(LocalDate day, CurationRun run) {
    queries.runToCompletion(query.sql(day, lake.of(day, run)));
  }
}
