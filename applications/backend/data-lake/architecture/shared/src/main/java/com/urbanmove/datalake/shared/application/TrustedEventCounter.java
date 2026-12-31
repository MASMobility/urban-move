package com.urbanmove.datalake.shared.application;

import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.domain.model.EventFile;
import com.urbanmove.datalake.shared.domain.model.LakeZone;
import com.urbanmove.shared.ports.out.ObjectLister;
import java.time.LocalDate;

public record TrustedEventCounter(ObjectLister lake, CuratedDataset dataset) {

  public long countEventsOf(LocalDate day) {
    return lake.list(LakeZone.TRUSTED.dayPrefix(day)).stream()
        .map(EventFile::parse)
        .filter(dataset::includes)
        .mapToLong(EventFile::events)
        .sum();
  }
}
