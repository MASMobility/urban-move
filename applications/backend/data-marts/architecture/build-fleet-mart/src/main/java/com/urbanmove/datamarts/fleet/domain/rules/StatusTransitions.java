package com.urbanmove.datamarts.fleet.domain.rules;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.VehicleStatus;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.AVAILABLE;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.CHARGING;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.CHECK_UP;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.IN_USE;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.LOW_BATTERY;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.READY_FOR_SERVICE;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.RELOCATING;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.REPAIRING;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.RESERVED;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.RETIRED;
import static com.urbanmove.datamarts.fleet.domain.model.VehicleStatus.WITHDRAWN;
import static com.urbanmove.datamarts.fleet.domain.rules.EventPattern.on;

public final class StatusTransitions {

  private static final Set<VehicleStatus> BEFORE_AN_ORDER = from(AVAILABLE, RESERVED, LOW_BATTERY, WITHDRAWN);
  private static final Set<VehicleStatus> WITH_AN_ORDER = from(LOW_BATTERY, CHARGING, REPAIRING, CHECK_UP, READY_FOR_SERVICE);

  private static final List<StatusRule> RULES =
      List.of(
          new StatusRule(on("VehicleReserved"), from(AVAILABLE), RESERVED),
          new StatusRule(on("ReservationCancelled"), from(RESERVED), AVAILABLE),
          new StatusRule(on("ReservationExpired"), from(RESERVED), AVAILABLE),
          new StatusRule(on("RideStarted"), from(RESERVED), IN_USE),
          new StatusRule(on("RideFinished"), from(IN_USE), AVAILABLE),
          new StatusRule(on("VehicleBatteryLow"), from(AVAILABLE), LOW_BATTERY),
          new StatusRule(
              on("VehicleWithdrawnForMaintenance").withReason("battery_low"),
              from(AVAILABLE, RESERVED, LOW_BATTERY),
              LOW_BATTERY),
          new StatusRule(
              on("VehicleWithdrawnForMaintenance").withTask("recharge"),
              BEFORE_AN_ORDER,
              CHARGING),
          new StatusRule(
              on("VehicleWithdrawnForMaintenance").withTask("repair"),
              BEFORE_AN_ORDER,
              REPAIRING),
          new StatusRule(
              on("VehicleWithdrawnForMaintenance").withTask("check_up"),
              BEFORE_AN_ORDER,
              CHECK_UP),
          new StatusRule(
              on("MaintenanceOrderUpdated").withStatus("in_progress"),
              from(LOW_BATTERY),
              CHARGING),
          new StatusRule(
              on("MaintenanceOrderUpdated").withStatus("ready"),
              from(CHARGING, REPAIRING, CHECK_UP),
              READY_FOR_SERVICE),
          new StatusRule(
              on("MaintenanceOrderUpdated").withStatus("cancelled"),
              WITH_AN_ORDER,
              AVAILABLE),
          new StatusRule(on("VehicleReturnedToService"), from(READY_FOR_SERVICE), AVAILABLE),
          new StatusRule(
              on("RelocationOrderUpdated").withStatus("in_progress"),
              from(AVAILABLE, RESERVED),
              RELOCATING),
          new StatusRule(
              on("RelocationOrderUpdated").withStatus("cancelled"),
              from(RELOCATING),
              AVAILABLE),
          new StatusRule(on("RelocationOrderCompleted"), from(RELOCATING), AVAILABLE),
          new StatusRule(
              on("VehicleStatusChanged").withStatus("withdrawn"),
              from(AVAILABLE),
              WITHDRAWN),
          new StatusRule(
              on("VehicleStatusChanged").withStatus("available"),
              from(WITHDRAWN),
              AVAILABLE),
          new StatusRule(on("VehicleRetired"), anyExcept(IN_USE, RETIRED), RETIRED));

  private StatusTransitions() {}

  public static Optional<StatusRule> causedBy(FleetEvent event) {
    return RULES.stream().filter(rule -> rule.isCausedBy(event)).findFirst();
  }

  private static Set<VehicleStatus> from(VehicleStatus... statuses) {
    return Set.of(statuses);
  }

  private static Set<VehicleStatus> anyExcept(VehicleStatus first, VehicleStatus second) {
    return EnumSet.complementOf(EnumSet.of(first, second));
  }
}
