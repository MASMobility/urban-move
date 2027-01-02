package com.urbanmove.datalake.curatetelemetry.adapters.out;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datalake.shared.adapters.out.CurateDayQuery;
import com.urbanmove.shared.adapters.ResourceReader;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CurateTelemetryQueryTest {

  private final String sql =
      new CurateDayQuery(ResourceReader.read("/curate-telemetry.sql"), "urbanmove_test")
          .sql(LocalDate.of(2026, 12, 31), "s3://lake/curated/telemetry/run=1/");

  @Test
  void readsTheReadingsOfOneDayAndWritesToTheGivenFolder() {
    assertTrue(sql.contains("FROM \"urbanmove_test\".\"trusted_events\""));
    assertTrue(sql.contains("WHERE day = '2026-12-31' AND event_type = 'TelemetryReported'"));
    assertTrue(sql.contains("TO 's3://lake/curated/telemetry/run=1/'"));
    assertFalse(sql.contains("{{"), "every placeholder must be replaced");
  }

  @Test
  void aReadingThatArrivedTwiceCountsAsOne() {
    assertTrue(sql.contains("PARTITION BY event_id"));
    assertTrue(sql.contains("WHERE copy = 1"));
  }
}
