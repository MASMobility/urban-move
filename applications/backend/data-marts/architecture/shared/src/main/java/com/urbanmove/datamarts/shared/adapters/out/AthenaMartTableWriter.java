package com.urbanmove.datamarts.shared.adapters.out;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.out.MartTableWriter;
import com.urbanmove.shared.adapters.out.AthenaQueryRunner;
import java.time.Instant;

public record AthenaMartTableWriter(
    AthenaQueryRunner queries, String lakeDatabase, MartTableAddress address)
    implements MartTableWriter {

  private static final LakeQuery UNLOAD = LakeQuery.fromResource("/unload-mart-table.sql");

  @Override
  public void write(MartTable table, Instant run) {
    queries.runToCompletion(
        UNLOAD
            .with("select", LakeQuery.fromResource("/%s.sql".formatted(table.name())).template())
            .with("database", lakeDatabase)
            .with("destination", address.of(table, run))
            .template());
  }
}
