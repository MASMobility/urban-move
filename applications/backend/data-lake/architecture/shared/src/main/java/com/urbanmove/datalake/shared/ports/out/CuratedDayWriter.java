package com.urbanmove.datalake.shared.ports.out;

import com.urbanmove.datalake.shared.domain.model.CurationRun;
import java.time.LocalDate;

public interface CuratedDayWriter {

  void write(LocalDate day, CurationRun run);
}
