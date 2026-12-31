package com.urbanmove.datamarts.fleet;

import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.FleetEventDetails;
import com.urbanmove.datamarts.fleet.domain.model.VehicleIdentity;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

public final class SampleFleetEvent {

  private static final Map<String, String> SHORT_NAMES =
      Map.of(
          "Withdrawn", "VehicleWithdrawnForMaintenance",
          "OrderIs", "MaintenanceOrderUpdated",
          "Returned", "VehicleReturnedToService",
          "MoveIs", "RelocationOrderUpdated",
          "StaffSays", "VehicleStatusChanged");

  private SampleFleetEvent() {}

  public static FleetEvent purchase(String vehicleId, String at) {
    VehicleIdentity identity =
        new VehicleIdentity(
            vehicleId, "scooter", "Model S", "serial-1", LocalDate.of(2026, 12, 1));
    return new FleetEvent(
        vehicleId, "VehiclePurchased", Instant.parse(at), inZone("zone-a"), Optional.of(identity));
  }

  public static FleetEvent event(String vehicleId, String shortName, String at) {
    String[] parts = shortName.split(":");
    String type = SHORT_NAMES.getOrDefault(parts[0], parts[0]);
    return new FleetEvent(
        vehicleId, type, Instant.parse(at), detailsOf(type, parts), Optional.empty());
  }

  private static FleetEventDetails detailsOf(String type, String[] parts) {
    return new FleetEventDetails(
        Optional.of("zone-" + type), part(parts, 1), part(parts, 1), part(parts, 2));
  }

  private static FleetEventDetails inZone(String zoneId) {
    return new FleetEventDetails(
        Optional.of(zoneId), Optional.empty(), Optional.empty(), Optional.empty());
  }

  private static Optional<String> part(String[] parts, int position) {
    return Optional.of(parts).filter(all -> all.length > position).map(all -> all[position]);
  }
}
