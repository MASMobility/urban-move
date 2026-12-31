package com.urbanmove.datamarts.fleet.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.shared.FakeAthenaClient;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class AthenaFleetEventReaderTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 13);

  private final FakeAthenaClient athena =
      new FakeAthenaClient(
          "event_type", "occurred_at", "vehicle_id", "vehicle_ids", "zone_id", "status", "reason",
          "task_type", "vehicle_type", "model", "serial_number", "purchased_on");

  @Test
  void aRelocationIsOneEventForEachOfItsVehicles() {
    athena.row(
        "RelocationOrderCompleted", "2026-12-13 10:00:00.000", null, "[\"v-1\",\"v-2\"]", "zone-b",
        null, null, null, null, null, null, null);

    assertEquals(List.of("v-1", "v-2"), events().stream().map(FleetEvent::vehicleId).toList());
  }

  @Test
  void onlyAPurchaseCarriesWhatTheVehicleIs() {
    athena.row(
        "VehiclePurchased", "2026-12-13 10:00:00.000", "v-1", null, "zone-a", null, null, null,
        "bike", "Model B", "serial-1", "2026-12-01");
    athena.row(
        "VehicleReserved", "2026-12-13 11:00:00.000", "v-1", null, "zone-a", "pending", null, null,
        null, null, null, null);

    assertEquals("bike", events().get(0).purchased().orElseThrow().type());
    assertTrue(events().get(1).purchased().isEmpty());
  }

  private List<FleetEvent> events() {
    return new AthenaFleetEventReader(athena.lakeReader()).inOrderBetween(DAY, DAY);
  }
}
