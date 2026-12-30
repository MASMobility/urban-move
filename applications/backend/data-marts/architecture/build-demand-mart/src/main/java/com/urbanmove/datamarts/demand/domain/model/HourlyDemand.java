package com.urbanmove.datamarts.demand.domain.model;

import java.util.Map;

public record HourlyDemand(ZoneHour zoneHour, Map<String, VehicleMovements> byVehicleType) {

  public VehicleMovements total() {
    return byVehicleType.values().stream().reduce(VehicleMovements.NONE, VehicleMovements::plus);
  }
}
