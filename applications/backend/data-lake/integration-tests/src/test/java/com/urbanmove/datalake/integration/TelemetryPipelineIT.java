package com.urbanmove.datalake.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.datalake.curate.adapters.in.CurateEventsHandler;
import com.urbanmove.datalake.curatetelemetry.adapters.in.CurateTelemetryHandler;
import com.urbanmove.datalake.ingest.adapters.in.IngestEventsHandler;
import com.urbanmove.datalake.validate.adapters.in.ValidateEventsHandler;
import com.urbanmove.telemetry.adapters.in.ReportReadingsHandler;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named = "AWS_ENDPOINT_URL", matches = "https://127\\.0\\.0\\.1:\\d+")
@EnabledIfEnvironmentVariable(named = "LAKE_PREFIX", matches = ".+")
class TelemetryPipelineIT {

  @BeforeAll
  static void theEmulatorMustNotTakeTheMessages() {
    DeployedLake.stopTakingMessages();
  }

  @Test
  void everyValidReadingReachesTheCuratedTableExactlyOnce() throws Exception {
    String vehicle = UUID.randomUUID().toString();
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    String today = LocalDate.ofInstant(now, ZoneOffset.UTC).toString();
    String extras = ",\"speedKmh\":12.5,\"odometerKm\":340.2,\"faultCodes\":[\"E1\"]";
    String low = readingOf(vehicle, now, 15, extras);
    String impossible = readingOf(vehicle, now, 180, "");

    DeployedLake.send("telemetry-readings", packageOf(low, impossible));
    DeployedLake.send("telemetry-readings", packageOf(low));
    DeployedLake.send("telemetry-readings", "not json " + vehicle);

    assertEquals(2, DeployedLake.failuresOf("telemetry-readings", new ReportReadingsHandler()));
    DeployedLake.consume("ingest-events", new IngestEventsHandler());
    DeployedLake.consume("validate-events", new ValidateEventsHandler());

    assertEquals(4, DeployedLake.linesIn("raw/events/", vehicle));
    assertEquals(4, DeployedLake.linesIn("trusted/events/day=" + today, vehicle));
    assertEquals(0, DeployedLake.linesIn("rejected/events/", vehicle));

    CurateTelemetryHandler curate = new CurateTelemetryHandler();
    assertTrue(curate.handleRequest(Map.of(), null).contains(today));
    assertTrue(new CurateEventsHandler().handleRequest(Map.of(), null).contains(today));

    assertEquals(
        List.of(List.of("15", "28.1", "-15.4", "12.5", "340.2", "[E1]", now.toString())),
        DeployedLake.query(
            """
            SELECT battery_level, latitude, longitude, speed_kmh, odometer_km, fault_codes,
              date_format(recorded_at, '%%Y-%%m-%%dT%%H:%%i:%%sZ')
            FROM curated_telemetry
            WHERE day = '%s' AND vehicle_id = '%s'"""
                .formatted(today, vehicle)));
    assertEquals(
        List.of(List.of("VehicleBatteryLow", "fleet")),
        DeployedLake.query(
            """
            SELECT event_type, event_domain
            FROM curated_events
            WHERE day = '%s' AND vehicle_id = '%s'"""
                .formatted(today, vehicle)));

    assertEquals(
        List.of(), curate.handleRequest(Map.of(), null), "nothing is new, so nothing is rebuilt");
  }

  private static String readingOf(String vehicle, Instant time, int battery, String extras) {
    return """
        {"vehicleId":"%s","timestamp":"%s","location":{"lat":28.1,"lng":-15.4},"batteryLevel":%d%s}"""
        .formatted(vehicle, time, battery, extras);
  }

  private static String packageOf(String... readings) {
    return "{\"readings\":[%s]}".formatted(String.join(",", readings));
  }
}
