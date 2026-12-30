package com.urbanmove.datamarts.demand.adapters.out;

import com.urbanmove.datamarts.demand.domain.model.HourlyDemand;
import com.urbanmove.datamarts.demand.domain.model.VehicleMovements;
import com.urbanmove.datamarts.demand.ports.out.DemandStore;
import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItem;
import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItemWriter;
import java.util.List;
import java.util.Map;

public record DynamoDbDemandStore(DynamoDbItemWriter hours) implements DemandStore {

  @Override
  public void replace(List<HourlyDemand> demand) {
    hours.replace(demand.stream().map(DynamoDbDemandStore::toItem).toList());
  }

  private static DynamoDbItem toItem(HourlyDemand demand) {
    return withMovements(new DynamoDbItem(), demand.total())
        .text("zoneId", demand.zoneHour().zoneId())
        .text("hour", demand.zoneHour().hour())
        .text("day", demand.zoneHour().day())
        .group("byVehicleType", toGroup(demand.byVehicleType()));
  }

  private static DynamoDbItem toGroup(Map<String, VehicleMovements> byVehicleType) {
    DynamoDbItem group = new DynamoDbItem();
    byVehicleType.forEach(
        (type, movements) -> group.group(type, withMovements(new DynamoDbItem(), movements)));
    return group;
  }

  private static DynamoDbItem withMovements(DynamoDbItem item, VehicleMovements movements) {
    return item.number("reservations", movements.reservations())
        .number("departures", movements.departures())
        .number("arrivals", movements.arrivals())
        .number("balance", movements.balance())
        .number("alerts", movements.alerts());
  }
}
