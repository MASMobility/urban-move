package com.urbanmove.datalake.integration;

import static com.urbanmove.shared.SampleEvent.rideFinished;
import static com.urbanmove.shared.SampleEvent.vehicleBatteryLow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.datalake.curate.adapters.in.CurateEventsHandler;
import com.urbanmove.datalake.ingest.adapters.in.IngestEventsHandler;
import com.urbanmove.datalake.validate.adapters.in.ValidateEventsHandler;
import com.urbanmove.shared.configuration.AwsClientFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import software.amazon.awssdk.services.eventbridge.EventBridgeClient;
import software.amazon.awssdk.services.eventbridge.model.PutEventsRequestEntry;
import software.amazon.awssdk.services.eventbridge.model.PutEventsResponse;

@EnabledIfEnvironmentVariable(named = "AWS_ENDPOINT_URL", matches = "https://127\\.0\\.0\\.1:\\d+")
@EnabledIfEnvironmentVariable(named = "LAKE_PREFIX", matches = ".+")
class LakePipelineIT {

  private static final String PREFIX = DeployedLake.PREFIX;
  private static final ObjectMapper JSON = new ObjectMapper();

  private static final EventBridgeClient BUS = AwsClientFactory.create(EventBridgeClient.builder());

  @BeforeAll
  static void theEmulatorMustNotTakeTheMessages() {
    DeployedLake.stopTakingMessages();
  }

  @Test
  void everyValidEventReachesTheCuratedTableExactlyOnce() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    String today = LocalDate.ofInstant(now, ZoneOffset.UTC).toString();
    String ride = UUID.randomUUID().toString();
    String battery = UUID.randomUUID().toString();
    String broken = UUID.randomUUID().toString();

    publish(
        rideFinished(ride, now.toString()),
        rideFinished(ride, now.toString()),
        vehicleBatteryLow(battery).replace("2026-12-13T10:00:00Z", now.toString()),
        rideFinished(broken, now.toString()).replace("\"userId\":\"user-1\",", ""));
    DeployedLake.consume("ingest-events", new IngestEventsHandler());
    DeployedLake.consume("validate-events", new ValidateEventsHandler());

    assertEquals(4, DeployedLake.linesIn("raw/events/", ride, battery, broken));
    assertEquals(3, DeployedLake.linesIn("trusted/events/day=" + today, ride, battery, broken));
    assertEquals(1, DeployedLake.linesIn("rejected/events/", ride, battery, broken));

    CurateEventsHandler curate = new CurateEventsHandler();
    assertTrue(curate.handleRequest(Map.of(), null).contains(today));

    assertEquals(
        List.of(
            List.of("RideFinished", "rides", "zone-a", "zone-b", "20.0", "350", now.toString()),
            List.of("VehicleBatteryLow", "fleet", "", "", "", "", now.toString())),
        DeployedLake.query(
            """
            SELECT event_type, event_domain, from_zone_id, to_zone_id, duration_min, cost_cents,
              date_format(occurred_at, '%%Y-%%m-%%dT%%H:%%i:%%sZ')
            FROM curated_events
            WHERE day = '%s' AND event_id IN ('%s', '%s', '%s')
            ORDER BY event_type"""
                .formatted(today, ride, battery, broken)));

    assertEquals(
        List.of(), curate.handleRequest(Map.of(), null), "nothing is new, so nothing is rebuilt");
    assertEquals(
        List.of(today), curate.handleRequest(Map.of("from", today, "to", today), null));
    assertEquals(
        List.of(List.of("1")),
        DeployedLake.query(
            "SELECT count(*) FROM curated_events WHERE event_id = '%s'".formatted(ride)));
  }

  private static void publish(String... events) {
    List<PutEventsRequestEntry> entries =
        Stream.of(events).map(LakePipelineIT::parse).map(LakePipelineIT::toEntry).toList();
    PutEventsResponse response = BUS.putEvents(request -> request.entries(entries));
    assertEquals(0, response.failedEntryCount());
  }

  private static PutEventsRequestEntry toEntry(JsonNode event) {
    return PutEventsRequestEntry.builder()
        .eventBusName(PREFIX + "-bus")
        .source(event.path("source").asText())
        .detailType(event.path("detail-type").asText())
        .detail(event.path("detail").toString())
        .build();
  }

  private static JsonNode parse(String json) {
    try {
      return JSON.readTree(json);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
