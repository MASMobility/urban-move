package com.urbanmove.datamarts.fleet.adapters.out;

import com.urbanmove.datamarts.fleet.domain.model.VehicleState;
import java.time.LocalDate;
import java.util.Map;

final class VehicleRowSerializer {

  private VehicleRowSerializer() {}

  static Map<String, Object> write(LocalDate day, VehicleState vehicle) {
    return Map.ofEntries(
        Map.entry("day", day),
        Map.entry("vehicle_id", vehicle.identity().vehicleId()),
        Map.entry("vehicle_type", vehicle.identity().type()),
        Map.entry("model", vehicle.identity().model()),
        Map.entry("serial_number", vehicle.identity().serialNumber()),
        Map.entry("purchased_on", vehicle.identity().purchasedOn()),
        Map.entry("zone_id", vehicle.zoneId()),
        Map.entry("status", vehicle.status().label()),
        Map.entry("status_since", UtcTimestampSerializer.write(vehicle.statusSince())),
        Map.entry("low_battery", vehicle.lowBattery()),
        Map.entry("status_after_ride", vehicle.statusAfterRide().label()));
  }
}
