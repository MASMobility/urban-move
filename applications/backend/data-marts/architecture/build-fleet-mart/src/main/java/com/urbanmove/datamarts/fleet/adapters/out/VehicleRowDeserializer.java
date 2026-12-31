package com.urbanmove.datamarts.fleet.adapters.out;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datamarts.fleet.domain.model.VehicleIdentity;
import com.urbanmove.datamarts.fleet.domain.model.VehicleState;
import com.urbanmove.datamarts.fleet.domain.model.VehicleStatus;
import java.time.LocalDate;

final class VehicleRowDeserializer {

  private VehicleRowDeserializer() {}

  static VehicleState read(JsonNode row) {
    return new VehicleState(
        readIdentity(row),
        row.path("zone_id").asText(),
        VehicleStatus.ofLabel(row.path("status").asText()),
        UtcTimestampDeserializer.read(row.path("status_since").asText()),
        row.path("low_battery").asBoolean(),
        VehicleStatus.ofLabel(row.path("status_after_ride").asText()));
  }

  private static VehicleIdentity readIdentity(JsonNode row) {
    return new VehicleIdentity(
        row.path("vehicle_id").asText(),
        row.path("vehicle_type").asText(),
        row.path("model").asText(),
        row.path("serial_number").asText(),
        LocalDate.parse(row.path("purchased_on").asText()));
  }
}
