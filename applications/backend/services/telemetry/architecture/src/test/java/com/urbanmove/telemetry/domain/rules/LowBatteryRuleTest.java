package com.urbanmove.telemetry.domain.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urbanmove.shared.domain.model.DomainEvent;
import com.urbanmove.telemetry.domain.model.Location;
import com.urbanmove.telemetry.domain.model.Reading;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LowBatteryRuleTest {

  private final LowBatteryRule rule = new LowBatteryRule(20);

  @Test
  void warnsOnlyBelowTheThreshold() {
    assertTrue(rule.warningFor(reading("10:00:00", 20)).isEmpty());
    assertTrue(rule.warningFor(reading("10:00:00", 19)).isPresent());
  }

  @Test
  void theWarningsOfOneHourAreTheSameEvent() {
    assertEquals(warningIdAt("10:00:00"), warningIdAt("10:59:59"));
    assertNotEquals(warningIdAt("10:59:59"), warningIdAt("11:00:00"));
  }

  @Test
  void theWarningSaysWhichReadingCausedIt() {
    Reading low = reading("10:00:00", 5);

    assertEquals(Optional.of(low.id()), rule.warningFor(low).orElseThrow().causationId());
  }

  private String warningIdAt(String time) {
    return rule.warningFor(reading(time, 5)).map(DomainEvent::id).orElseThrow();
  }

  private static Reading reading(String time, int battery) {
    return new Reading(
        "v-1",
        Instant.parse("2026-12-31T%sZ".formatted(time)),
        new Location(28.1, -15.4),
        battery,
        Optional.empty(),
        Optional.empty(),
        List.of());
  }
}
