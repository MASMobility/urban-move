package com.urbanmove.datamarts.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.fasterxml.jackson.databind.JsonNode;
import com.urbanmove.datalake.curate.adapters.in.CurateEventsHandler;
import com.urbanmove.datamarts.bookings.adapters.in.BuildBookingsMartHandler;
import com.urbanmove.datamarts.demand.adapters.in.BuildDemandMartHandler;
import com.urbanmove.datamarts.fleet.adapters.in.BuildFleetMartHandler;
import com.urbanmove.datamarts.maintenance.adapters.in.BuildMaintenanceMartHandler;
import com.urbanmove.datamarts.relocation.adapters.in.BuildRelocationMartHandler;
import com.urbanmove.datamarts.rides.adapters.in.BuildRidesMartHandler;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.configuration.AthenaFactory;
import com.urbanmove.datamarts.zones.adapters.in.BuildZonesMartHandler;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.JsonSerializer;
import com.urbanmove.shared.adapters.out.S3ObjectStore;
import com.urbanmove.shared.configuration.AwsClientFactory;
import com.urbanmove.shared.configuration.LambdaConfiguration;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.services.athena.AthenaClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.neptunedata.NeptunedataClient;
import software.amazon.awssdk.services.rdsdata.RdsDataClient;
import software.amazon.awssdk.services.rdsdata.model.RecordsFormatType;
import software.amazon.awssdk.services.s3.S3Client;

@EnabledIfEnvironmentVariable(named = "AWS_ENDPOINT_URL", matches = "https://127\\.0\\.0\\.1:\\d+")
@EnabledIfEnvironmentVariable(named = "NEPTUNE_ENDPOINT", matches = "127\\.0\\.0\\.1:\\d+")
class MartBuildersIT {

  private static final Map<String, Object> CHANGED_DAYS =
      Map.of("days", List.of("2026-12-12", "2026-12-13"));

  private static final DynamoDbClient DYNAMODB = AwsClientFactory.create(DynamoDbClient.builder());
  private static final RdsDataClient AURORA = AwsClientFactory.create(RdsDataClient.builder());

  @BeforeAll
  static void theMartsAreBuiltTwice() {
    S3Client s3 = AwsClientFactory.create(S3Client.builder());
    new SampleLake(new S3ObjectStore(s3, System.getenv("BUCKET_DATALAKE"))).fill();
    new CurateEventsHandler()
        .handleRequest(Map.of("from", "2026-12-12", "to", "2026-12-13"), null);
    buildEveryMart();
    buildEveryMart();
  }

  @Test
  void theFleetKnowsWhereEachVehicleWasAtTheEndOfEachDay() {
    assertEquals(
        """
        [{"day":"2026-12-12","vehicle_id":"vehicle-1","zone_id":"zone-a","status":"reserved"},\
        {"day":"2026-12-12","vehicle_id":"vehicle-2","zone_id":"zone-a","status":"available"},\
        {"day":"2026-12-13","vehicle_id":"vehicle-1","zone_id":"zone-a","status":"available"},\
        {"day":"2026-12-13","vehicle_id":"vehicle-2","zone_id":"zone-a","status":"ready_for_service"}]""",
        sql(
            """
            SELECT CAST(day AS text) AS day, vehicle_id, zone_id, status FROM fleet.vehicle_days
            WHERE day <= CAST('2026-12-13' AS date) ORDER BY day, vehicle_id"""));
  }

  @Test
  void theFleetKnowsWhenEachVehicleChanged() {
    assertEquals(
        """
        [{"changed_at":"2026-12-12 08:00","status":"available","zone_id":"zone-a"},\
        {"changed_at":"2026-12-12 23:55","status":"reserved","zone_id":"zone-a"},\
        {"changed_at":"2026-12-13 00:05","status":"in_use","zone_id":"zone-a"},\
        {"changed_at":"2026-12-13 00:25","status":"available","zone_id":"zone-b"}]""",
        sql(
            """
            SELECT substr(CAST(changed_at AS text), 1, 16) AS changed_at, status, zone_id
            FROM fleet.vehicle_changes
            WHERE vehicle_id = 'vehicle-1' AND changed_at < CAST('2026-12-13 13:00' AS timestamp)
            ORDER BY changed_at"""));
  }

  @Test
  void aReservationThatBecameARideAfterMidnightCountsOnTheDayItWasMade() {
    assertEquals("converted", item("BOOKINGS_MART", "reservationId", "res-1").get("status").s());
    assertEquals("cancelled", item("BOOKINGS_MART", "reservationId", "res-2").get("status").s());

    Map<String, AttributeValue> totals =
        item("BOOKINGS_TOTALS_MART", "day", "2026-12-12", "zoneId", "zone-a");
    assertEquals("1", totals.get("made").n());
    assertEquals("1", totals.get("converted").n());
  }

  @Test
  void theDemandOfAnHourIsSeparatedByVehicleType() {
    Map<String, AttributeValue> departure =
        item("DEMAND_MART", "zoneId", "zone-a", "hour", "2026-12-13T00");
    assertEquals("-1", departure.get("balance").n());
    assertEquals("1", departure.get("byVehicleType").m().get("scooter").m().get("departures").n());
    assertEquals(
        "1", item("DEMAND_MART", "zoneId", "zone-b", "hour", "2026-12-13T00").get("arrivals").n());
  }

  @Test
  void anAlertCountsInTheZoneAndHourInWhichItWasAsked() {
    Map<String, AttributeValue> hour =
        item("DEMAND_MART", "zoneId", "zone-a", "hour", "2026-12-13T10");
    assertEquals("2", hour.get("alerts").n());
    assertEquals("1", hour.get("byVehicleType").m().get("scooter").m().get("alerts").n());
    assertEquals("1", hour.get("byVehicleType").m().get("any").m().get("alerts").n());
  }

  @Test
  void anUpdatedZoneKeepsWhatTheUpdateDidNotMention() {
    Map<String, AttributeValue> zone = item("ZONES_MART", "zoneId", "zone-b");

    assertEquals("Vegueta", zone.get("name").s());
    assertEquals("10", zone.get("capacity").n());
    assertEquals("2", zone.get("version").n());

    List<AttributeValue> restrictions = zone.get("restrictions").l();
    assertEquals("no_parking", restrictions.getFirst().m().get("type").s());
    assertEquals("17:00", restrictions.getLast().m().get("schedule").m().get("to").s());
    assertFalse(zone.containsKey("deletedAt"));
  }

  @Test
  void theRideJoinsItsTwoZonesOnce() {
    JsonNode rides =
        JsonDeserializer.read(
            cypher(
                """
                MATCH (a:Zone)-[r:RIDE {rideId: 'ride-1'}]->(b:Zone)
                RETURN a.zoneId AS start, b.zoneId AS finish, count(r) AS rides,
                  sum(r.costCents) AS cents"""));

    assertEquals(1, rides.path("results").size());
    assertEquals("zone-a", rides.path("results").path(0).path("start").asText());
    assertEquals("zone-b", rides.path("results").path(0).path("finish").asText());
    assertEquals(1, rides.path("results").path(0).path("rides").asInt());
    assertEquals(350, rides.path("results").path(0).path("cents").asInt());
  }

  @Test
  void theOrdersAreReadableWithAthena() {
    assertEquals(
        List.of("order-1 ready staff-1 2026-12-13 12:30:00.000"),
        orders(
            "SELECT concat(order_id, ' ', status, ' ', assigned_to, ' ', CAST(ready_at AS varchar))"
                + " AS line FROM {{orders}}.maintenance_orders WHERE closed_at IS NULL"));
    assertEquals(
        List.of("order-2 completed 2026-12-13 15:30:00.000 90"),
        orders(
            "SELECT concat_ws(' ', order_id, status, CAST(closed_at AS varchar),"
                + " CAST(minutes_out_of_service AS varchar))"
                + " AS line FROM {{orders}}.maintenance_orders WHERE closed_at IS NOT NULL"));
    assertEquals(
        List.of("incident-1 brakes"),
        orders("SELECT concat(incident_id, ' ', category) AS line FROM {{orders}}.incidents"));
    assertEquals(
        List.of("move-1 completed 1 10 30"),
        orders(
            "SELECT concat_ws(' ', order_id, status, CAST(vehicle_count AS varchar),"
                + " CAST(minutes_until_started AS varchar), CAST(minutes_moving AS varchar))"
                + " AS line FROM {{orders}}.relocation_orders"));
  }

  private static void buildEveryMart() {
    new BuildFleetMartHandler().handleRequest(CHANGED_DAYS, null);
    new BuildBookingsMartHandler().handleRequest(CHANGED_DAYS, null);
    new BuildDemandMartHandler().handleRequest(CHANGED_DAYS, null);
    new BuildZonesMartHandler().handleRequest(CHANGED_DAYS, null);
    new BuildRidesMartHandler().handleRequest(CHANGED_DAYS, null);
    new BuildMaintenanceMartHandler().handleRequest(CHANGED_DAYS, null);
    new BuildRelocationMartHandler().handleRequest(CHANGED_DAYS, null);
  }

  private static String sql(String statement) {
    return AURORA
        .executeStatement(
            request ->
                request
                    .resourceArn(System.getenv("AURORA_CLUSTER_ARN"))
                    .secretArn(System.getenv("AURORA_SECRET_ARN"))
                    .database(System.getenv("AURORA_DATABASE"))
                    .sql(statement)
                    .formatRecordsAs(RecordsFormatType.JSON))
        .formattedRecords();
  }

  private static Map<String, AttributeValue> item(String table, String key, String value) {
    return item(table, Map.of(key, AttributeValue.fromS(value)));
  }

  private static Map<String, AttributeValue> item(
      String table, String hash, String hashValue, String range, String rangeValue) {
    return item(
        table,
        Map.of(hash, AttributeValue.fromS(hashValue), range, AttributeValue.fromS(rangeValue)));
  }

  private static Map<String, AttributeValue> item(String table, Map<String, AttributeValue> key) {
    return DYNAMODB
        .getItem(request -> request.tableName(System.getenv("TABLE_" + table)).key(key))
        .item();
  }

  private static String cypher(String query) {
    NeptunedataClient neptune =
        AwsClientFactory.create(
            NeptunedataClient.builder()
                .endpointOverride(URI.create("https://" + System.getenv("NEPTUNE_ENDPOINT"))));
    return "{\"results\":%s}"
        .formatted(
            JsonSerializer.write(
                neptune
                    .executeOpenCypherQuery(request -> request.openCypherQuery(query))
                    .results()
                    .unwrap()));
  }

  private static List<String> orders(String sql) {
    AthenaFactory athena =
        new AthenaFactory(
            LambdaConfiguration.fromEnvironment(),
            AwsClientFactory.create(AthenaClient.builder()));
    return athena
        .lakeReader()
        .read(
            new LakeQuery(sql).with("orders", System.getenv("ORDERS_DATABASE")),
            row -> row.text("line"));
  }
}
