package com.urbanmove.datalake.shared.adapters.out;

import com.urbanmove.datalake.shared.domain.model.CurationRun;
import com.urbanmove.datalake.shared.ports.out.CuratedDayWriter;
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
