package com.urbanmove.datalake.shared.domain.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datalake.shared.domain.model.CurationRun;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RebuildThresholdTest {

  private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

  private final RebuildThreshold threshold = new RebuildThreshold(500, Duration.ofMinutes(15));

  @ParameterizedTest(name = "{0} new events, {1} minutes after the last rebuild: {2}")
  @CsvSource({
    "0, 5, false",
    "0, 600, false",
    "1, 14, false",
    "1, 15, true",
    "499, 5, false",
    "500, 5, true",
    "-3, 20, true"
  })
  void rebuildsOnTrafficOrOnTime(long newEvents, long minutes, boolean expected) {
    CurationRun last = new CurationRun(1000, NOW.minus(Duration.ofMinutes(minutes)));

    assertEquals(expected, threshold.isReachedBy(1000 + newEvents, last, NOW));
  }
}
