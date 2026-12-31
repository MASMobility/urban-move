package com.urbanmove.telemetry.adapters.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.shared.RecordingActivityLog;
import com.urbanmove.shared.SampleSqsEvent;
import com.urbanmove.shared.domain.model.DomainEvent;
import com.urbanmove.telemetry.application.WarningReadingReporter;
import com.urbanmove.telemetry.domain.rules.LowBatteryRule;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReportReadingsHandlerTest {

  private final List<DomainEvent> published = new ArrayList<>();
  private final ReportReadingsHandler handler =
      new ReportReadingsHandler(
          new WarningReadingReporter(new LowBatteryRule(20), published::addAll),
          new RecordingActivityLog());

  @Test
  void everyReadingOfAPackageBecomesAnEvent() {
    assertEquals(List.of(), failedAfter(packageOf(reading("10:00", 80), reading("10:01", 79))));

    assertEquals(List.of("TelemetryReported", "TelemetryReported"), publishedTypes());
  }

  @Test
  void aLowBatteryAlsoRaisesAWarning() {
    assertEquals(List.of(), failedAfter(packageOf(reading("10:00", 19))));

    assertEquals(List.of("TelemetryReported", "VehicleBatteryLow"), publishedTypes());
  }

  @Test
  void aReadingThatArrivesTwiceIsTheSameEvent() {
    failedAfter(packageOf(reading("10:00", 80)), packageOf(reading("10:00", 80)));

    assertEquals(1, published.stream().map(DomainEvent::id).distinct().count());
  }

  @Test
  void anImpossibleReadingDoesNotStopTheOthersAndItsPackageIsKept() {
    String mixed = packageOf(reading("10:00", 180), reading("10:01", 80));

    assertEquals(List.of("message-0"), failedAfter(mixed, packageOf(reading("10:02", 70))));

    assertEquals(List.of("TelemetryReported", "TelemetryReported"), publishedTypes());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "not json",
        "{}",
        "{\"readings\":[]}",
        "{\"readings\":[{\"vehicleId\":\"v-1\"}]}",
        "{\"readings\":[{\"vehicleId\":\"v-1\",\"timestamp\":\"yesterday\"}]}"
      })
  void aPackageThatCannotBeReadIsKeptForItsDeadLetterQueue(String body) {
    assertEquals(List.of("message-0"), failedAfter(body));

    assertEquals(List.of(), published);
  }

  @Test
  void ifTheBusFailsEveryPackageIsRetried() {
    ReportReadingsHandler broken =
        new ReportReadingsHandler(
            readings -> {
              throw new IllegalStateException("no bus");
            },
            new RecordingActivityLog());

    assertThrows(
        IllegalStateException.class,
        () -> broken.handleRequest(SampleSqsEvent.of(packageOf(reading("10:00", 80))), null));
  }

  private List<String> failedAfter(String... bodies) {
    return SampleSqsEvent.failedIds(handler.handleRequest(SampleSqsEvent.of(bodies), null));
  }

  private List<String> publishedTypes() {
    return published.stream().map(DomainEvent::type).toList();
  }

  private static String packageOf(String... readings) {
    return "{\"readings\":[%s]}".formatted(String.join(",", readings));
  }

  private static String reading(String time, int battery) {
    return """
        {"vehicleId":"v-1","timestamp":"2026-12-31T%s:00Z","batteryLevel":%d,\
        "location":{"lat":28.1,"lng":-15.4}}"""
        .formatted(time, battery);
  }
}
