package com.urbanmove.datamarts.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.shared.FakeAthenaClient;
import com.urbanmove.datamarts.shared.domain.model.MartTable;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AthenaMartTableWriterTest {

  @Test
  void aTableIsWrittenAsParquetInTheFolderOfItsRun() {
    FakeAthenaClient athena = new FakeAthenaClient();
    MartTableAddress address = new MartTableAddress("orders");

    new AthenaMartTableWriter(athena.queryRunner(), "lake", address)
        .write(
            new MartTable("maintenance", "sample_table"),
            Instant.parse("2026-12-13T10:00:00Z"));

    assertEquals(
        List.of(
            """
            UNLOAD (
            SELECT 1 FROM "lake"."curated_events"
            )
            TO 's3://orders/maintenance/sample_table/run=20261213T100000.000Z/'
            WITH (format = 'PARQUET', compression = 'SNAPPY')"""),
        athena.queries.stream().map(AthenaMartTableWriterTest::normalized).toList());
  }

  private static String normalized(String sql) {
    return sql.replace("\r", "").replaceAll("\n+", "\n").strip();
  }
}
