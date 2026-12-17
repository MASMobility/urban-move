package com.urbanmove.shared.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.shared.RecordingActivityLog;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BatchOutcomeTest {

  private final RecordingActivityLog log = new RecordingActivityLog();

  @Test
  void anItemThatFailsDoesNotStopTheOthers() {
    BatchOutcome<Integer> outcome =
        BatchOutcome.ofEach(List.of("1", "two", "3"), Integer::parseInt, log);

    assertEquals(List.of(1, 3), outcome.results());
    assertEquals(1, outcome.failures().size());
    assertEquals(1, log.errors.size());
  }

  @Test
  void aStepWithoutResultIsNotAFailure() {
    BatchOutcome<String> outcome =
        BatchOutcome.ofEachOptional(List.of("a"), item -> Optional.empty(), log);

    assertEquals(List.of(), outcome.resultsOrThrow());
  }

  @Test
  void theErrorCarriesEveryFailure() {
    BatchOutcome<Integer> first = BatchOutcome.ofEach(List.of("1", "two"), Integer::parseInt, log);
    BatchOutcome<Integer> second = BatchOutcome.ofEach(List.of("three"), Integer::parseInt, log);

    IllegalStateException error =
        assertThrows(IllegalStateException.class, first.and(second)::resultsOrThrow);
    assertEquals(2, error.getSuppressed().length);
  }
}
