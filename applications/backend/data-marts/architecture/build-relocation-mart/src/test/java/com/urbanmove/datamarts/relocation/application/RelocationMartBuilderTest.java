package com.urbanmove.datamarts.relocation.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.relocation.adapters.out.AthenaRelocationOrderReader;
import com.urbanmove.datamarts.relocation.adapters.out.JsonRelocationOrderWriter;
import com.urbanmove.datamarts.shared.FakeAthenaClient;
import com.urbanmove.datamarts.shared.adapters.out.JsonRowWriter;
import com.urbanmove.datamarts.shared.application.MartTableReplacer;
import com.urbanmove.shared.InMemoryObjectStore;
import com.urbanmove.shared.domain.rules.RunRetention;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RelocationMartBuilderTest {

  private static final Instant NOW = Instant.parse("2026-12-13T20:00:00Z");

  private final InMemoryObjectStore files = new InMemoryObjectStore();
  private final List<String> published = new ArrayList<>();

  @Test
  void theOrdersAreSavedAsJsonBeforeTheyAreConverted() {
    FakeAthenaClient athena =
        new FakeAthenaClient(
                "order_id", "from_zone_id", "to_zone_id", "source", "hotspot_event_id",
                "vehicle_ids", "last_status", "assigned_crew", "created_at", "assigned_at",
                "started_at", "cancelled_at", "completed_at")
            .row(
                "move-1", "zone-b", "zone-a", "manual", null, "[\"vehicle-1\",\"vehicle-2\"]",
                "in_progress", "crew-1", "2026-12-13 13:00:00.000", null,
                "2026-12-13 13:10:00.000", null, "2026-12-13 13:40:00.000");

    build(athena);

    assertEquals(
        Map.of(
            "relocation/relocation_orders_json/run=20261213T200000.000Z/rows.json",
            """
            {"order_id":"move-1","from_zone_id":"zone-b","to_zone_id":"zone-a",\
            "source":"manual","vehicle_ids":"[\\"vehicle-1\\",\\"vehicle-2\\"]",\
            "vehicle_count":2,"status":"completed","assigned_crew":"crew-1",\
            "created_at":"2026-12-13 13:00:00.000","started_at":"2026-12-13 13:10:00.000",\
            "closed_at":"2026-12-13 13:40:00.000","minutes_until_started":10,\
            "minutes_moving":30}""",
            "relocation/relocation_orders/run=20261213T200000.000Z/part-0",
            "converted"),
        files.files);
    assertEquals(List.of("relocation_orders_json", "relocation_orders"), published);
  }

  private void build(FakeAthenaClient athena) {
    MartTableReplacer tables =
        new MartTableReplacer(
            (table, run) -> published.add(table.name()),
            files,
            new RunRetention(Duration.ofHours(1)),
            Clock.fixed(NOW, ZoneOffset.UTC));
    new RelocationMartBuilder(
            new AthenaRelocationOrderReader(athena.lakeReader()),
            new JsonRelocationOrderWriter(new JsonRowWriter(files)),
            (table, run) -> files.write(table.folderOf(run) + "part-0", "converted"),
            tables)
        .build(List.of(LocalDate.of(2026, 12, 13)));
  }
}
