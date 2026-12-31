package com.urbanmove.datamarts.fleet.adapters.out;

import com.urbanmove.datamarts.fleet.domain.model.VehicleChange;
import java.util.Map;

final class VehicleChangeRowSerializer {

  private VehicleChangeRowSerializer() {}

  static Map<String, Object> write(VehicleChange change) {
    return Map.of(
        "vehicle_id", change.vehicleId(),
        "changed_at", UtcTimestampSerializer.write(change.changedAt()),
        "zone_id", change.zoneId(),
        "status", change.status().label());
  }
}
