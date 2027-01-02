package com.urbanmove.datalake.shared.domain.model;

import com.urbanmove.shared.domain.model.RunName;
import java.time.LocalDate;

public final class CurationRunFolder {

  private CurationRunFolder() {}

  public static String of(CuratedDataset dataset, LocalDate day, CurationRun run) {
    return dataset.dayPrefix(day) + RunName.of(run.startedAt()) + "/";
  }
}
