package com.urbanmove.datamarts.shared.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.datamarts.shared.FakeAthenaClient;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AthenaLakeReaderTest {

  private static final LakeQuery QUERY =
      new LakeQuery("SELECT * FROM {{database}}.events WHERE day IN ({{days}})");

  @Test
  void everyPageIsReadAndTheHeaderIsNotARow() {
    FakeAthenaClient athena = new FakeAthenaClient("id").row("a").row("b").row("c").row("d");

    assertEquals(
        List.of("a", "b", "c", "d"), athena.lakeReader().read(QUERY, row -> row.text("id")));
  }

  @Test
  void theQueryNamesTheDatabaseAndTheDays() {
    FakeAthenaClient athena = new FakeAthenaClient("id");

    athena
        .lakeReader()
        .read(
            QUERY.onDays(List.of(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 13))),
            row -> row);

    assertEquals(
        List.of("SELECT * FROM lake.events WHERE day IN ('2026-12-12', '2026-12-13')"),
        athena.queries);
  }

  @Test
  void aColumnWithoutValueIsEmptyAndTimesAreUtc() {
    LakeRow row =
        new FakeAthenaClient("at", "zone")
            .row("2026-12-13 10:59:01.120", null)
            .lakeReader()
            .read(QUERY, any -> any)
            .getFirst();

    assertEquals(Instant.parse("2026-12-13T10:59:01.120Z"), row.instant("at"));
    assertEquals(Optional.empty(), row.optionalText("zone"));
    assertThrows(IllegalStateException.class, () -> row.text("zone"));
  }
}
