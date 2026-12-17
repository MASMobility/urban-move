package com.urbanmove.datalake.curate.adapters.out;

import com.urbanmove.datalake.curate.domain.model.CurationRun;
import com.urbanmove.datalake.curate.domain.model.CurationRunFolder;
import java.time.LocalDate;

public record LakeAddress(String bucket) {

  String of(LocalDate day, CurationRun run) {
    return "s3://%s/%s".formatted(bucket, CurationRunFolder.of(day, run));
  }
}
