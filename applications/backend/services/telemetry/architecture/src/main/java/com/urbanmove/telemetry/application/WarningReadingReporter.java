package com.urbanmove.telemetry.application;

import com.urbanmove.shared.domain.model.DomainEvent;
import com.urbanmove.shared.ports.out.EventPublisher;
import com.urbanmove.telemetry.domain.model.Reading;
import com.urbanmove.telemetry.domain.rules.LowBatteryRule;
import com.urbanmove.telemetry.ports.in.ReadingReporter;
import java.util.List;
import java.util.stream.Stream;

public record WarningReadingReporter(LowBatteryRule lowBattery, EventPublisher publisher)
    implements ReadingReporter {

  @Override
  public void report(List<Reading> readings) {
    publisher.publish(readings.stream().flatMap(this::eventsOf).toList());
  }

  private Stream<DomainEvent> eventsOf(Reading reading) {
    return Stream.concat(
        Stream.of(reading.reported()), lowBattery.warningFor(reading).stream());
  }
}
