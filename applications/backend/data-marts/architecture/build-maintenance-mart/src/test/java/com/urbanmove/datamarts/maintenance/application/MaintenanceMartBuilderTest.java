package com.urbanmove.datamarts.maintenance.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.maintenance.adapters.out.AthenaMaintenanceOrderReader;
import com.urbanmove.datamarts.maintenance.adapters.out.JsonMaintenanceOrderWriter;
import com.urbanmove.datamarts.shared.FakeAthenaClient;
import com.urbanmove.datamarts.shared.adapters.out.JsonRowWriter;
import com.urbanmove.datamarts.shared.application.MartTableReplacer;
import com.urbanmove.datamarts.shared.ports.out.MartTableWriter;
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

class MaintenanceMartBuilderTest {

  private static final Instant NOW = Instant.parse("2026-12-13T20:00:00Z");

  private final InMemoryObjectStore files = new InMemoryObjectStore();
  private final List<String> published = new ArrayList<>();

  @Test
  void theOrdersAreSavedAsJsonBeforeTheyAreConverted() {
    FakeAthenaClient athena =
        new FakeAthenaClient(
                "order_id", "vehicle_id", "task_type", "reason", "incident_id", "zone_id",
                "last_status", "assigned_to", "opened_at", "started_at", "ready_at",
                "cancelled_at", "completed_at")
            .row(
                "order-1", "vehicle-1", "repair", "incident", "incident-1", "zone-a", "ready",
                "staff-1", "2026-12-13 10:00:00.000", "2026-12-13 10:15:00.000",
                "2026-12-13 11:00:00.000", null, "2026-12-13 11:30:00.000")
            .row(
                "order-2", "vehicle-2", "recharge", "battery_low", null, null, null, null,
                "2026-12-13 12:00:00.000", null, null, null, null);

    build(athena);

    assertEquals(
        Map.of(
            "maintenance/maintenance_orders_json/run=20261213T200000.000Z/rows.json",
            """
            {"order_id":"order-1","vehicle_id":"vehicle-1","task_type":"repair",\
            "reason":"incident","incident_id":"incident-1","zone_id":"zone-a",\
            "status":"completed","assigned_to":"staff-1",\
            "opened_at":"2026-12-13 10:00:00.000","started_at":"2026-12-13 10:15:00.000",\
            "ready_at":"2026-12-13 11:00:00.000","closed_at":"2026-12-13 11:30:00.000",\
            "minutes_out_of_service":90}
            {"order_id":"order-2","vehicle_id":"vehicle-2","task_type":"recharge",\
            "reason":"battery_low","status":"open","opened_at":"2026-12-13 12:00:00.000"}""",
            "maintenance/maintenance_orders/run=20261213T200000.000Z/part-0",
            "converted",
            "maintenance/incidents/run=20261213T200000.000Z/part-0",
            "incidents"),
        files.files);
    assertEquals(
        List.of("maintenance_orders_json", "maintenance_orders", "incidents"), published);
  }

  private void build(FakeAthenaClient athena) {
    new MaintenanceMartBuilder(
            new AthenaMaintenanceOrderReader(athena.lakeReader()),
            new JsonMaintenanceOrderWriter(new JsonRowWriter(files)),
            writerOf("converted"),
            writerOf("incidents"),
            tables())
        .build(List.of(LocalDate.of(2026, 12, 13)));
  }

  private MartTableWriter writerOf(String content) {
    return (table, run) -> files.write(table.folderOf(run) + "part-0", content);
  }

  private MartTableReplacer tables() {
    return new MartTableReplacer(
        (table, run) -> published.add(table.name()),
        files,
        new RunRetention(Duration.ofHours(1)),
        Clock.fixed(NOW, ZoneOffset.UTC));
  }
}
