package com.urbanmove.datamarts.demand.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.demand.adapters.out.AthenaDemandReader;
import com.urbanmove.datamarts.demand.adapters.out.DynamoDbDemandStore;
import com.urbanmove.datamarts.shared.FakeAthenaClient;
import com.urbanmove.datamarts.shared.InMemoryDynamoDbClient;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

class DemandMartBuilderTest {

  private final FakeAthenaClient athena =
      new FakeAthenaClient(
              "zone_id", "hour", "vehicle_type", "reservations", "departures", "arrivals", "alerts")
          .row("zone-a", "2026-12-13T10", "scooter", "4", "3", "1", "0")
          .row("zone-a", "2026-12-13T10", "bike", "1", "1", "2", "2")
          .row("zone-a", "2026-12-13T10", "any", "0", "0", "0", "1")
          .row("zone-b", "2026-12-13T10", "bike", "0", "0", "1", "0");
  private final InMemoryDynamoDbClient dynamoDb = new InMemoryDynamoDbClient();

  @Test
  void everyZoneAndHourIsOneItemWithItsVehicleTypesInside() {
    new DemandMartBuilder(
            new AthenaDemandReader(athena.lakeReader()),
            new DynamoDbDemandStore(dynamoDb.writerOf("demand")))
        .build(List.of(LocalDate.of(2026, 12, 13)));

    assertEquals(2, dynamoDb.itemsOf("demand").size());
    Map<String, AttributeValue> zoneA = itemOf("zone-a");
    assertEquals("2026-12-13", zoneA.get("day").s());
    assertEquals("5", zoneA.get("reservations").n());
    assertEquals("-1", zoneA.get("balance").n());
    assertEquals("3", zoneA.get("alerts").n());
    assertEquals("-2", zoneA.get("byVehicleType").m().get("scooter").m().get("balance").n());
  }

  private Map<String, AttributeValue> itemOf(String zoneId) {
    return dynamoDb.itemsOf("demand").stream()
        .filter(item -> item.get("zoneId").s().equals(zoneId))
        .findFirst()
        .orElseThrow();
  }
}
