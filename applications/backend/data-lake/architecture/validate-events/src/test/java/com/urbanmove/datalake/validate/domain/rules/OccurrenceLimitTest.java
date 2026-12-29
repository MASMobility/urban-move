package com.urbanmove.datalake.validate.domain.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datalake.validate.domain.model.TrustedCheckedEvent;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OccurrenceLimitTest {

  private static final OccurrenceLimit LIMIT = new OccurrenceLimit(Duration.ofMinutes(5));
  private static final Instant ARRIVAL = Instant.parse("2026-12-13T10:00:00Z");

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    "days before it arrived,        2026-12-01T10:00:00Z, false",
    "just before it arrived,        2026-12-13T09:59:59Z, false",
    "a clock five minutes ahead,    2026-12-13T10:05:00Z, false",
    "more than five minutes ahead,  2026-12-13T10:05:01Z, true",
    "years ahead,                   2035-01-01T00:00:00Z, true"
  })
  void onlyAnEventFromTheFutureExceedsIt(String moment, Instant occurredAt, boolean exceeded) {
    assertEquals(exceeded, LIMIT.isExceededBy(eventOf(occurredAt)), moment);
  }

  private static TrustedCheckedEvent eventOf(Instant occurredAt) {
    return new TrustedCheckedEvent(
        "event-1", "RideFinished", 1, occurredAt, ARRIVAL, "rides", "flow-1", null, "{}");
  }
}
