package com.urbanmove.datamarts.shared.adapters.out;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import java.time.Instant;

public record MartTableAddress(String bucket) {

  String of(MartTable table, Instant run) {
    return "s3://%s/%s".formatted(bucket, table.folderOf(run));
  }
}
