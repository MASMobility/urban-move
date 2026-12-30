package com.urbanmove.datalake.curate.domain.model;

import com.urbanmove.datalake.shared.domain.model.LakeZone;
import com.urbanmove.shared.domain.model.RunName;
import java.time.LocalDate;

public final class CurationRunFolder {

  private CurationRunFolder() {}

  public static String of(LocalDate day, CurationRun run) {
    return LakeZone.CURATED.dayPrefix(day) + RunName.of(run.startedAt()) + "/";
  }
}
