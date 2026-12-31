package com.urbanmove.datalake.validate.adapters.out;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.urbanmove.datalake.validate.domain.model.RejectedCheckedEvent;
import com.urbanmove.shared.SampleEvent;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SchemaEventCheckerTest {

  private static final SchemaEventChecker CONTRACT = SchemaEventChecker.load();
  private static final String VALID =
      SampleEvent.rideFinished(SampleEvent.eventId(1), "2026-12-13T10:00:00Z");

  @Test
  void acceptsValidEvents() {
    assertEquals(List.of(), problemsOf(VALID));
    assertEquals(List.of(), problemsOf(SampleEvent.vehicleBatteryLow(SampleEvent.eventId(2))));
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "missing field        | \"userId\":\"user-1\",        | ``",
        "empty id             | \"userId\":\"user-1\"         | \"userId\":\"\"",
        "unknown field        | \"rideId\":\"ride-1\"         | \"rideId\":\"ride-1\",\"email\":\"a\"",
        "wrong type           | \"durationMin\":20            | \"durationMin\":\"20\"",
        "negative cost        | \"amountCents\":350           | \"amountCents\":-1",
        "cost not in cents    | \"amountCents\":350           | \"amountCents\":3.5",
        "not a date           | \"occurredAt\":\"2026-12-13T10:00:00Z\" | \"occurredAt\":\"today\"",
        "date with a space    | \"occurredAt\":\"2026-12-13T10:00:00Z\" | \"occurredAt\":\"2026-12-13 10:00:00Z\"",
        "leap second          | \"occurredAt\":\"2026-12-13T10:00:00Z\" | \"occurredAt\":\"2016-12-31T23:59:60Z\"",
        "another type inside  | \"eventType\":\"RideFinished\" | \"eventType\":\"RideStarted\"",
        "another producer     | \"source\":\"urbanmove.rides\" | \"source\":\"urbanmove.zones\"",
        "unknown event        | \"detail-type\":\"RideFinished\" | \"detail-type\":\"RideEaten\""
      })
  void rejects(String reason, String original, String changed) {
    String broken = VALID.replace(original, changed == null ? "" : changed);

    assertFalse(broken.equals(VALID), "the test must change the event");
    assertFalse(problemsOf(broken).isEmpty(), reason);
  }

  private static List<String> problemsOf(String event) {
    return CONTRACT.check(event) instanceof RejectedCheckedEvent rejected
        ? rejected.problems()
        : List.of();
  }
}
