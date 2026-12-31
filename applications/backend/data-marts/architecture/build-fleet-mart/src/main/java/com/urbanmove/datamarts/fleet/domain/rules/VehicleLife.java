package com.urbanmove.datamarts.fleet.domain.rules;

import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.VehicleIdentity;
import com.urbanmove.datamarts.fleet.domain.model.VehicleState;
import com.urbanmove.datamarts.fleet.domain.model.VehicleStatus;
import java.util.Optional;
import java.util.Set;

public final class VehicleLife {

  private static final Set<String> WAIT_FOR_THE_RIDE_TO_FINISH =
      Set.of(
          "VehicleWithdrawnForMaintenance", "MaintenanceOrderUpdated", "VehicleReturnedToService");

  private VehicleLife() {}

  public static Optional<VehicleState> after(Optional<VehicleState> vehicle, FleetEvent event) {
    return vehicle
        .map(known -> change(rememberBattery(known, event), event))
        .or(() -> event.purchased().map(identity -> purchase(identity, event)));
  }

  private static VehicleState purchase(VehicleIdentity identity, FleetEvent event) {
    return VehicleState.onTheStreet(
        identity, event.details().zoneId().orElseThrow(), event.occurredAt());
  }

  private static VehicleState rememberBattery(VehicleState vehicle, FleetEvent event) {
    return switch (event.type()) {
      case "VehicleBatteryLow" -> vehicle.withLowBattery(true);
      case "VehicleReturnedToService" -> vehicle.withLowBattery(isStillLow(vehicle, event));
      default -> vehicle;
    };
  }

  private static boolean isStillLow(VehicleState vehicle, FleetEvent event) {
    return vehicle.lowBattery() && !event.details().taskType().equals(Optional.of("recharge"));
  }

  private static VehicleState change(VehicleState vehicle, FleetEvent event) {
    return StatusTransitions.causedBy(event)
        .map(rule -> apply(vehicle, rule, event))
        .orElse(vehicle);
  }

  private static VehicleState apply(VehicleState vehicle, StatusRule rule, FleetEvent event) {
    return isRiding(vehicle) && WAIT_FOR_THE_RIDE_TO_FINISH.contains(event.type())
        ? applyAfterRide(vehicle, rule)
        : applyNow(vehicle, rule, event);
  }

  private static VehicleState applyAfterRide(VehicleState vehicle, StatusRule rule) {
    return rule.appliesTo(vehicle.statusAfterRide())
        ? vehicle.withStatusAfterRide(rule.to())
        : vehicle;
  }

  private static VehicleState applyNow(VehicleState vehicle, StatusRule rule, FleetEvent event) {
    return rule.appliesTo(vehicle.status())
        ? vehicle
            .withStatus(nextStatus(vehicle, rule), event.occurredAt())
            .movedTo(event.details().zoneId().orElse(vehicle.zoneId()))
        : vehicle;
  }

  private static VehicleStatus nextStatus(VehicleState vehicle, StatusRule rule) {
    VehicleStatus next = isRiding(vehicle) ? vehicle.statusAfterRide() : rule.to();
    return next == VehicleStatus.AVAILABLE && vehicle.lowBattery()
        ? VehicleStatus.LOW_BATTERY
        : next;
  }

  private static boolean isRiding(VehicleState vehicle) {
    return vehicle.status() == VehicleStatus.IN_USE;
  }
}
