package com.urbanmove.datamarts.demand.domain.rules;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

import com.urbanmove.datamarts.demand.domain.model.DemandCount;
import com.urbanmove.datamarts.demand.domain.model.HourlyDemand;
import com.urbanmove.datamarts.demand.domain.model.VehicleMovements;
import java.util.List;

public final class DemandGrouper {

  private DemandGrouper() {}

  public static List<HourlyDemand> byZoneHour(List<DemandCount> counts) {
    return counts.stream()
        .collect(
            groupingBy(
                DemandCount::zoneHour,
                toMap(DemandCount::vehicleType, DemandCount::movements, VehicleMovements::plus)))
        .entrySet()
        .stream()
        .map(grouped -> new HourlyDemand(grouped.getKey(), grouped.getValue()))
        .toList();
  }
}
