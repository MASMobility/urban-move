package com.urbanmove.datalake.curate.application;

import com.urbanmove.datalake.shared.domain.model.EventFile;
import com.urbanmove.datalake.shared.domain.model.LakeZone;
import com.urbanmove.shared.ports.out.ObjectLister;
import java.time.LocalDate;

public record TrustedEventCounter(ObjectLister lake) {

  public long countEventsOf(LocalDate day) {
    return lake.list(LakeZone.TRUSTED.dayPrefix(day)).stream()
        .map(EventFile::parse)
        .mapToLong(EventFile::events)
        .sum();
  }
}
