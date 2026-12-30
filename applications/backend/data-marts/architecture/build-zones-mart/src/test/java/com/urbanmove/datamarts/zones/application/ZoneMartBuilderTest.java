package com.urbanmove.datamarts.zones.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datamarts.shared.FakeAthenaClient;
import com.urbanmove.datamarts.zones.adapters.out.AthenaZoneChangeReader;
import com.urbanmove.datamarts.zones.adapters.out.DynamoDbZoneStore;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemResponse;

class ZoneMartBuilderTest {

  private static final String CREATED =
      """
      {"zoneId":"zone-a","changeType":"created","version":1,"kind":"parking_zone","name":"Triana",
       "parentZoneId":null,"capacity":12,"geometry":{"type":"Polygon","coordinates":[]}}""";
  private static final String DELETED =
      """
      {"zoneId":"zone-a","changeType":"deleted","version":2}""";

  private static final String RESTRICTED =
      """
      {"zoneId":"zone-a","changeType":"updated","version":2,"restrictions":[
       {"restrictionId":"r-1","type":"no_parking","name":"Hospital entrance",
        "geometry":{"type":"Polygon","coordinates":[[1]]}},
       {"restrictionId":"r-2","type":"parking_hours","name":"Shopping street",
        "geometry":{"type":"Polygon","coordinates":[[2]]},
        "schedule":{"days":["mon","fri"],"from":"09:00","to":"17:00"}}]}""";

  private final RecordingDynamoDbClient dynamoDb = new RecordingDynamoDbClient();

  @Test
  void theChangesOfAZoneAreAppliedInTheOrderOfTheirVersions() {
    build(row(DELETED), row(CREATED));

    assertEquals(List.of("1", "2"), dynamoDb.versions());
  }

  @Test
  void onlyTheFieldsOfTheEventAreWritten() {
    build(row(CREATED));

    UpdateItemRequest update = dynamoDb.updates.getFirst();
    assertEquals("Triana", update.expressionAttributeValues().get(":name").s());
    assertEquals("12", update.expressionAttributeValues().get(":capacity").n());
    assertFalse(update.expressionAttributeValues().containsKey(":parentZoneId"));
    assertTrue(update.updateExpression().endsWith("REMOVE #deletedAt"));
  }

  @Test
  void eachRestrictionKeepsItsOwnGeometryAndRule() {
    build(row(RESTRICTED));

    List<AttributeValue> restrictions = dynamoDb.lastValue(":restrictions").l();
    Map<String, AttributeValue> noParking = restrictions.getFirst().m();
    Map<String, AttributeValue> parkingHours = restrictions.getLast().m();
    assertEquals(2, restrictions.size());
    assertEquals("no_parking", noParking.get("type").s());
    assertEquals("{\"type\":\"Polygon\",\"coordinates\":[[1]]}", noParking.get("geometry").s());
    assertFalse(noParking.containsKey("schedule"));
    assertEquals("parking_hours", parkingHours.get("type").s());
    assertEquals("17:00", parkingHours.get("schedule").m().get("to").s());
    assertEquals("mon", parkingHours.get("schedule").m().get("days").l().getFirst().s());
  }

  @Test
  void anEmptyListRemovesTheRestrictionsAndNoListKeepsThem() {
    build(
        row("{\"changeType\":\"updated\",\"version\":3,\"restrictions\":[]}"),
        row("{\"changeType\":\"updated\",\"version\":4,\"capacity\":9}"));

    UpdateItemRequest emptied = dynamoDb.updates.getFirst();
    assertEquals(List.of(), emptied.expressionAttributeValues().get(":restrictions").l());
    assertNull(dynamoDb.lastValue(":restrictions"));
  }

  @Test
  void aDeletedZoneLeavesTheIndexOfKindsAndKeepsItsVersion() {
    build(row(DELETED));

    UpdateItemRequest update = dynamoDb.updates.getFirst();
    assertEquals(
        "SET #deletedAt = :deletedAt, #updatedAt = :updatedAt, #version = :version REMOVE #kind",
        update.updateExpression());
  }

  @Test
  void aChangeOlderThanTheStoredOneIsIgnored() {
    dynamoDb.storesANewerVersion = true;

    build(row(CREATED), row(DELETED));

    assertEquals(2, dynamoDb.updates.size());
  }

  @Test
  void aTypeOfChangeThatNobodyKnowsIsAnError() {
    String merged = CREATED.replace("created", "merged");

    assertThrows(IllegalArgumentException.class, () -> build(row(merged)));
    assertEquals(List.of(), dynamoDb.updates);
  }

  private void build(String[]... rows) {
    FakeAthenaClient athena = new FakeAthenaClient("zone_id", "occurred_at", "data");
    List.of(rows).forEach(athena::row);
    new ZoneMartBuilder(
            new AthenaZoneChangeReader(athena.lakeReader()),
            new DynamoDbZoneStore(dynamoDb, "zones"))
        .build(List.of(LocalDate.of(2026, 12, 13)));
  }

  private static String[] row(String data) {
    return new String[] {"zone-a", "2026-12-13 10:00:00.000", data};
  }

  private static final class RecordingDynamoDbClient implements DynamoDbClient {
    final List<UpdateItemRequest> updates = new ArrayList<>();
    boolean storesANewerVersion;

    @Override
    public UpdateItemResponse updateItem(UpdateItemRequest request) {
      updates.add(request);
      if (storesANewerVersion) {
        throw ConditionalCheckFailedException.builder().message("older").build();
      }
      return UpdateItemResponse.builder().build();
    }

    AttributeValue lastValue(String name) {
      return updates.getLast().expressionAttributeValues().get(name);
    }

    List<String> versions() {
      return updates.stream()
          .map(update -> update.expressionAttributeValues().get(":version").n())
          .toList();
    }

    @Override
    public String serviceName() {
      return "dynamodb";
    }

    @Override
    public void close() {}
  }
}
