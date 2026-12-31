package com.urbanmove.datamarts.fleet.domain.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record FleetDay(
    LocalDate day, Map<String, VehicleState> vehicles, List<VehicleChange> changes) {

  public static FleetDay emptyOn(LocalDate day) {
    return endingWith(day, Map.of());
  }

  public static FleetDay endingWith(LocalDate day, Map<String, VehicleState> vehicles) {
    return new FleetDay(day, vehicles, List.of());
  }

  public LocalDate nextDay() {
    return day.plusDays(1);
  }
}
