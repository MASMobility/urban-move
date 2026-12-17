package com.urbanmove.datalake.curate.ports.out;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import java.time.LocalDate;

public interface CuratedDayWriter {

  void write(LocalDate day, CurationRun run);
}
