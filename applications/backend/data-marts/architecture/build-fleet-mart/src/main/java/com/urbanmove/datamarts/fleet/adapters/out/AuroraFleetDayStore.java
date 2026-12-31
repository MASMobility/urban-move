package com.urbanmove.datamarts.fleet.adapters.out;

import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datamarts.fleet.domain.model.FleetDay;
import com.urbanmove.datamarts.fleet.domain.model.VehicleState;
import com.urbanmove.datamarts.fleet.ports.out.FleetDayStore;
import com.urbanmove.shared.adapters.ResourceReader;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

public record AuroraFleetDayStore(AuroraDatabase aurora) implements FleetDayStore {

  private static final int VEHICLES_PER_PAGE = 1000;
  private static final String SCHEMA = ResourceReader.read("/fleet-schema.sql");
  private static final String LAST_DAY = ResourceReader.read("/last-day-before.sql");
  private static final String VEHICLES = ResourceReader.read("/vehicles-of-day.sql");
  private static final String DELETE_DAYS = ResourceReader.read("/delete-days.sql");
  private static final String DELETE_CHANGES = ResourceReader.read("/delete-changes.sql");
  private static final String INSERT_DAY = ResourceReader.read("/insert-vehicle-day.sql");
  private static final String INSERT_CHANGE = ResourceReader.read("/insert-vehicle-change.sql");

  @Override
  public void prepare() {
    Stream.of(SCHEMA.split(";")).filter(not(String::isBlank)).forEachOrdered(aurora::run);
  }

  @Override
  public Optional<FleetDay> lastBefore(LocalDate day) {
    return aurora
        .query(LAST_DAY, Map.of("day", day))
        .map(row -> row.path("day"))
        .filter(not(JsonNode::isNull))
        .map(last -> fleetDayOf(LocalDate.parse(last.asText())))
        .findFirst();
  }

  @Override
  public void replaceFrom(LocalDate firstDay, List<FleetDay> fleetDays) {
    aurora.inTransaction(
        transaction -> {
          deleteFrom(firstDay, transaction);
          aurora.runForEach(INSERT_DAY, rowsOf(fleetDays), transaction);
          aurora.runForEach(INSERT_CHANGE, changesOf(fleetDays), transaction);
        });
  }

  private void deleteFrom(LocalDate firstDay, String transaction) {
    List<Map<String, Object>> from = List.of(Map.of("first_day", firstDay));
    Stream.of(DELETE_DAYS, DELETE_CHANGES)
        .forEachOrdered(delete -> aurora.runForEach(delete, from, transaction));
  }

  private FleetDay fleetDayOf(LocalDate day) {
    Map<String, VehicleState> vehicles =
        Stream.iterate(page(day, ""), not(List::isEmpty), page -> page(day, lastIdOf(page)))
            .flatMap(List::stream)
            .collect(toMap(vehicle -> vehicle.identity().vehicleId(), Function.identity()));
    return FleetDay.endingWith(day, vehicles);
  }

  private List<VehicleState> page(LocalDate day, String afterVehicle) {
    Map<String, Object> parameters = Map.of("day", day, "after", afterVehicle);
    return aurora
        .query(VEHICLES.formatted(VEHICLES_PER_PAGE), parameters)
        .map(VehicleRowDeserializer::read)
        .toList();
  }

  private static String lastIdOf(List<VehicleState> page) {
    return page.getLast().identity().vehicleId();
  }

  private static List<Map<String, Object>> rowsOf(List<FleetDay> fleetDays) {
    return fleetDays.stream().flatMap(AuroraFleetDayStore::rowsOf).toList();
  }

  private static Stream<Map<String, Object>> rowsOf(FleetDay fleetDay) {
    return fleetDay.vehicles().values().stream()
        .map(vehicle -> VehicleRowSerializer.write(fleetDay.day(), vehicle));
  }

  private static List<Map<String, Object>> changesOf(List<FleetDay> fleetDays) {
    return fleetDays.stream()
        .flatMap(fleetDay -> fleetDay.changes().stream())
        .map(VehicleChangeRowSerializer::write)
        .toList();
  }
}
