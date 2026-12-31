package com.urbanmove.datamarts.fleet.domain.rules;

import static com.urbanmove.datamarts.fleet.SampleFleetEvent.event;
import static com.urbanmove.datamarts.fleet.SampleFleetEvent.purchase;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datamarts.fleet.domain.model.FleetDay;
import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.VehicleState;
import com.urbanmove.datamarts.fleet.domain.model.VehicleStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FleetReplayTest {

  private static final LocalDate DAY_12 = LocalDate.of(2026, 12, 12);
  private static final LocalDate DAY_13 = LocalDate.of(2026, 12, 13);

  @ParameterizedTest(name = "{0} leaves the vehicle {1}")
  @CsvSource(
      delimiter = '|',
      value = {
        "VehicleReserved | reserved",
        "VehicleReserved, ReservationExpired | available",
        "VehicleReserved, RideStarted | in_use",
        "VehicleReserved, RideStarted, RideFinished | available",
        "RideStarted | available",
        "VehicleBatteryLow | low_battery",
        "Withdrawn:battery_low:recharge | low_battery",
        "Withdrawn:battery_low:recharge, OrderIs:in_progress | charging",
        "Withdrawn:fault:repair | repairing",
        "Withdrawn:scheduled_check_up:check_up | check_up",
        "Withdrawn:fault:repair, OrderIs:ready | ready_for_service",
        "Withdrawn:fault:repair, OrderIs:ready, Returned::repair | available",
        "Withdrawn:fault:repair, OrderIs:cancelled | available",
        "VehicleReserved, Withdrawn:fault:repair, ReservationCancelled | repairing",
        "MoveIs:in_progress | relocating",
        "MoveIs:in_progress, RelocationOrderCompleted | available",
        "MoveIs:assigned | available",
        "StaffSays:withdrawn | withdrawn",
        "StaffSays:withdrawn, StaffSays:available | available",
        "VehicleRetired, VehicleReserved | retired",
        "VehicleReserved, RideStarted, VehicleRetired | in_use",
      })
  void theEventsOfAVehicleDecideItsStatus(String events, String status) {
    assertEquals(status, afterEvents(events).status().label());
  }

  @ParameterizedTest(name = "{0} leaves the vehicle {1}")
  @CsvSource(
      delimiter = '|',
      value = {
        "VehicleReserved, VehicleBatteryLow | reserved",
        "VehicleReserved, VehicleBatteryLow, ReservationExpired | low_battery",
        "VehicleReserved, RideStarted, VehicleBatteryLow, RideFinished | low_battery",
        "VehicleBatteryLow, Withdrawn:battery_low:recharge, OrderIs:in_progress, OrderIs:ready,"
            + " Returned::recharge | available",
        "VehicleBatteryLow, Withdrawn:fault:repair, OrderIs:ready, Returned::repair | low_battery",
      })
  void aLowBatteryIsRememberedUntilItIsRecharged(String events, String status) {
    assertEquals(status, afterEvents(events).status().label());
  }

  @ParameterizedTest(name = "{0} leaves the vehicle {1}")
  @CsvSource(
      delimiter = '|',
      value = {
        "VehicleReserved, RideStarted, Withdrawn:fault:repair | in_use",
        "VehicleReserved, RideStarted, Withdrawn:fault:repair, RideFinished | repairing",
        "VehicleReserved, RideStarted, Withdrawn:fault:repair, OrderIs:cancelled, RideFinished"
            + " | available",
        "VehicleReserved, RideStarted, Withdrawn:fault:repair, RideFinished, OrderIs:ready,"
            + " Returned::repair | available",
      })
  void anOrderOpenedDuringARideWaitsForItToFinish(String events, String status) {
    assertEquals(status, afterEvents(events).status().label());
  }

  @Test
  void aRideLeavesTheVehicleInItsLastZone() {
    VehicleState vehicle = afterEvents("VehicleReserved, RideStarted, RideFinished");

    assertEquals("zone-RideFinished", vehicle.zoneId());
  }

  @Test
  void aDayWithoutEventsRepeatsTheDayBefore() {
    List<FleetDay> days =
        FleetReplay.replay(
            FleetDay.emptyOn(DAY_12.minusDays(1)),
            List.of(purchase("vehicle-1", "2026-12-12T08:00:00Z")),
            DAY_13);

    assertEquals(List.of(DAY_12, DAY_13), days.stream().map(FleetDay::day).toList());
    assertEquals(days.get(0).vehicles(), days.get(1).vehicles());
  }

  @Test
  void anEventOfAVehicleThatWasNeverPurchasedIsIgnored() {
    List<FleetDay> days =
        FleetReplay.replay(
            FleetDay.emptyOn(DAY_12),
            List.of(event("ghost", "VehicleReserved", "2026-12-13T08:00:00Z")),
            DAY_13);

    assertTrue(days.getFirst().vehicles().isEmpty());
  }

  @Test
  void theMomentOfTheStatusOnlyChangesWithTheStatus() {
    VehicleState vehicle = afterEvents("VehicleBatteryLow, Withdrawn:battery_low:recharge");

    assertEquals(VehicleStatus.LOW_BATTERY, vehicle.status());
    assertEquals(Instant.parse("2026-12-13T09:00:00Z"), vehicle.statusSince());
    assertFalse(afterEvents("VehicleReserved").lowBattery());
  }

  @Test
  void everyChangeOfStatusOrZoneIsKeptWithItsMoment() {
    assertEquals(
        List.of(
            "08:00 zone-a available",
            "09:00 zone-VehicleReserved reserved",
            "10:00 zone-RideStarted in_use",
            "11:00 zone-RideFinished available"),
        changesAfter("VehicleReserved, RideStarted, RideFinished"));
  }

  @Test
  void anEventThatChangesNothingIsNotAChange() {
    assertEquals(
        List.of("08:00 zone-a available", "09:00 zone-VehicleReserved reserved"),
        changesAfter("VehicleReserved, VehicleBatteryLow"));
  }

  private static List<String> changesAfter(String names) {
    return dayWith(names).changes().stream()
        .map(
            change ->
                "%s %s %s"
                    .formatted(
                        LocalTime.ofInstant(change.changedAt(), ZoneOffset.UTC),
                        change.zoneId(),
                        change.status().label()))
        .toList();
  }

  private static VehicleState afterEvents(String names) {
    return dayWith(names).vehicles().get("vehicle-1");
  }

  private static FleetDay dayWith(String names) {
    return FleetReplay.replay(FleetDay.emptyOn(DAY_12), eventsNamed(names), DAY_13).getFirst();
  }

  private static List<FleetEvent> eventsNamed(String names) {
    List<String> shorts = List.of(names.split(",\\s*"));
    Stream<FleetEvent> events =
        shorts.stream()
            .map(
                name ->
                    event(
                        "vehicle-1",
                        name,
                        "2026-12-13T%02d:00:00Z".formatted(9 + shorts.indexOf(name))));
    return Stream.concat(Stream.of(purchase("vehicle-1", "2026-12-13T08:00:00Z")), events)
        .toList();
  }
}
