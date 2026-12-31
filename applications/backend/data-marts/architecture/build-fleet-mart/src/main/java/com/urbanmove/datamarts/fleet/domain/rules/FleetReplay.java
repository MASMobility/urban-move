package com.urbanmove.datamarts.fleet.domain.rules;

import static java.util.stream.Collectors.groupingBy;

import com.urbanmove.datamarts.fleet.domain.model.FleetDay;
import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.VehicleChange;
import com.urbanmove.datamarts.fleet.domain.model.VehicleState;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public final class FleetReplay {

  private FleetReplay() {}

  public static List<FleetDay> replay(
      FleetDay start, List<FleetEvent> events, LocalDate lastDay) {
    Map<LocalDate, List<FleetEvent>> byDay = events.stream().collect(groupingBy(FleetEvent::day));
    return Stream.iterate(start, fleetDay -> nextDay(fleetDay, byDay))
        .skip(1)
        .takeWhile(fleetDay -> !fleetDay.day().isAfter(lastDay))
        .toList();
  }

  private static FleetDay nextDay(FleetDay fleetDay, Map<LocalDate, List<FleetEvent>> byDay) {
    Map<String, VehicleState> vehicles = new HashMap<>(fleetDay.vehicles());
    List<FleetEvent> events = byDay.getOrDefault(fleetDay.nextDay(), List.of());
    List<VehicleChange> changes = new ArrayList<>();
    events.forEach(event -> apply(event, vehicles).ifPresent(changes::add));
    return new FleetDay(fleetDay.nextDay(), Map.copyOf(vehicles), List.copyOf(changes));
  }

  private static Optional<VehicleChange> apply(
      FleetEvent event, Map<String, VehicleState> vehicles) {
    Optional<VehicleState> before = Optional.ofNullable(vehicles.get(event.vehicleId()));
    Optional<VehicleState> after = VehicleLife.after(before, event);
    after.ifPresent(vehicle -> vehicles.put(event.vehicleId(), vehicle));
    return after.filter(vehicle -> isDifferent(before, vehicle)).map(now -> toChange(event, now));
  }

  private static boolean isDifferent(Optional<VehicleState> before, VehicleState after) {
    return before.filter(after::hasTheStatusAndZoneOf).isEmpty();
  }

  private static VehicleChange toChange(FleetEvent event, VehicleState vehicle) {
    return new VehicleChange(
        event.vehicleId(), event.occurredAt(), vehicle.zoneId(), vehicle.status());
  }
}
