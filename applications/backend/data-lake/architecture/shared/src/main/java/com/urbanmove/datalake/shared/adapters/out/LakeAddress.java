package com.urbanmove.datalake.shared.adapters.out;

import com.urbanmove.datalake.shared.domain.model.CuratedDataset;
import com.urbanmove.datalake.shared.domain.model.CurationRun;
import com.urbanmove.datalake.shared.domain.model.CurationRunFolder;
import java.time.LocalDate;

public record LakeAddress(String bucket, CuratedDataset dataset) {

  String of(LocalDate day, CurationRun run) {
    return "s3://%s/%s".formatted(bucket, CurationRunFolder.of(dataset, day, run));
  }
}
