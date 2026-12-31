package com.urbanmove.datalake.curate.adapters.out;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datalake.shared.adapters.out.CurateDayQuery;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.ResourceReader;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class CurateDayQueryTest {

  private final String sql =
      new CurateDayQuery(ResourceReader.read("/curate-events.sql"), "urbanmove_test")
          .sql(LocalDate.of(2026, 12, 13), "s3://lake/curated/events/run=1/");

  @Test
  void readsOneDayAndWritesToTheGivenFolder() {
    assertTrue(sql.contains("FROM \"urbanmove_test\".\"trusted_events\""));
    assertTrue(sql.contains("WHERE day = '2026-12-13'"));
    assertTrue(sql.contains("TO 's3://lake/curated/events/run=1/'"));
    assertFalse(sql.contains("{{"), "every placeholder must be replaced");
  }

  @Test
  void eachDomainHasItsFolderAndAthenaNeedsItsColumnLast() {
    assertTrue(sql.contains("partitioned_by = ARRAY['domain']"));
    assertTrue(sql.replaceAll("\\s+", " ").contains("event_domain AS domain FROM copies"));
  }

  @Test
  void everyBusEventHasADomain() {
    eventTypesOfTheContract()
        .filter(type -> !type.equals("TelemetryReported"))
        .forEach(type -> assertTrue(sql.contains("'" + type + "'"), type + " has no domain"));
  }

  private static Stream<String> eventTypesOfTheContract() {
    return JsonDeserializer.read(ResourceReader.read("/contracts/events.schema.json"))
        .path("oneOf")
        .valueStream()
        .map(option -> option.path("$ref").asText().substring("#/$defs/".length()));
  }
}
