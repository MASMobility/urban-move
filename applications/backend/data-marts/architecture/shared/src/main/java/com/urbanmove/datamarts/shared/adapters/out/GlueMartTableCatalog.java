package com.urbanmove.datamarts.shared.adapters.out;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.datamarts.shared.ports.out.MartTableCatalog;
import com.urbanmove.shared.adapters.out.GluePartitionedTable;
import java.time.Instant;
import java.util.Map;
import software.amazon.awssdk.services.glue.GlueClient;

public record GlueMartTableCatalog(GlueClient glue, String database, MartTableAddress address)
    implements MartTableCatalog {

  private static final String ONLY_PARTITION = "latest";

  @Override
  public void publish(MartTable table, Instant run) {
    new GluePartitionedTable(glue, database, table.name())
        .publish(ONLY_PARTITION, address.of(table, run), Map.of("started_at", run.toString()));
  }
}
