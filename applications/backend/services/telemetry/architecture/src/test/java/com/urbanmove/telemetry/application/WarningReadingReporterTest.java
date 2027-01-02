package com.urbanmove.telemetry.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.shared.EventContract;
import com.urbanmove.shared.FakeEventBridgeClient;
import com.urbanmove.shared.adapters.JsonDeserializer;
import com.urbanmove.shared.adapters.out.EventBridgeEventPublisher;
import com.urbanmove.shared.adapters.out.EventProducer;
import com.urbanmove.telemetry.domain.model.Location;
import com.urbanmove.telemetry.domain.model.Reading;
import com.urbanmove.telemetry.domain.rules.LowBatteryRule;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WarningReadingReporterTest {

  private static final EventProducer TELEMETRY =
      new EventProducer("Telemetry", "urbanmove.telemetry");

  private final FakeEventBridgeClient bus = new FakeEventBridgeClient();
  private final WarningReadingReporter reporter =
      new WarningReadingReporter(
          new LowBatteryRule(20), new EventBridgeEventPublisher(bus, "bus", TELEMETRY));

  @Test
  void everyEventFollowsTheContract() {
    reporter.report(List.of(completeReading(), smallestReading()));

    assertEquals(4, bus.sent().size());
    assertEquals(List.of(), bus.sent().stream().flatMap(EventContract::problemsOf).toList());
  }

  @Test
  void theEventKeepsEverythingTheReadingSays() {
    reporter.report(List.of(completeReading()));

    assertEquals(
        """
        {"batteryLevel":15,"faultCodes":["E1"],"location":{"lat":28.1,"lng":-15.4},\
        "odometerKm":340.2,"recordedAt":"2026-12-31T10:00:00Z","speedKmh":12.5,\
        "vehicleId":"v-1"}""",
        JsonDeserializer.read(bus.sent().getFirst().detail()).path("data").toString());
  }

  private static Reading completeReading() {
    return lowBattery(Optional.of(12.5), Optional.of(340.2), List.of("E1"));
  }

  private static Reading smallestReading() {
    return lowBattery(Optional.empty(), Optional.empty(), List.of());
  }

  private static Reading lowBattery(
      Optional<Double> speed, Optional<Double> odometer, List<String> faults) {
    return new Reading(
        "v-1",
        Instant.parse("2026-12-31T10:00:00Z"),
        new Location(28.1, -15.4),
        15,
        speed,
        odometer,
        faults);
  }
}
