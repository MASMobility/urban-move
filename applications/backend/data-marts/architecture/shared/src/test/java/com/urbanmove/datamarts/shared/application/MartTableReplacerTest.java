package com.urbanmove.datamarts.shared.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.datamarts.shared.domain.model.MartTable;
import com.urbanmove.shared.InMemoryObjectStore;
import com.urbanmove.shared.domain.rules.RunRetention;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MartTableReplacerTest {

  private static final MartTable ORDERS = new MartTable("maintenance", "orders");
  private static final Instant TEN = Instant.parse("2026-12-13T10:00:00Z");

  private final InMemoryObjectStore files = new InMemoryObjectStore();
  private final Map<MartTable, Instant> shown = new HashMap<>();

  @Test
  void theCatalogShowsTheNewestRun() {
    replaceAt(TEN);
    replaceAt(TEN.plusSeconds(300));

    assertEquals(Map.of(ORDERS, TEN.plusSeconds(300)), shown);
  }

  @Test
  void aReplacedRunIsDeletedWhenNoQueryCanStillBeReadingIt() {
    replaceAt(TEN);
    replaceAt(TEN.plusSeconds(300));
    assertEquals(2, files.files.size());

    replaceAt(TEN.plus(Duration.ofHours(2)));
    assertEquals(
        List.of(fileOf(TEN.plusSeconds(300)), fileOf(TEN.plus(Duration.ofHours(2)))),
        List.copyOf(files.files.keySet()));
  }

  @Test
  void aFailedQueryKeepsShowingThePreviousRun() {
    replaceAt(TEN);
    files.failWhenWritingUnder = "maintenance/";

    assertThrows(IllegalStateException.class, () -> replaceAt(TEN.plusSeconds(300)));
    assertEquals(Map.of(ORDERS, TEN), shown);
  }

  private void replaceAt(Instant now) {
    new MartTableReplacer(
            shown::put,
            files,
            new RunRetention(Duration.ofHours(1)),
            Clock.fixed(now, ZoneOffset.UTC))
        .replace(ORDERS, (table, run) -> files.write(table.folderOf(run) + "part-0", "rows"));
  }

  private static String fileOf(Instant run) {
    return ORDERS.folderOf(run) + "part-0";
  }
}
