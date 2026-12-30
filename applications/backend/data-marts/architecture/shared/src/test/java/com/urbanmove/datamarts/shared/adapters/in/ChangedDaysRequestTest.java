package com.urbanmove.datamarts.shared.adapters.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChangedDaysRequestTest {

  @Test
  void theDaysAreReadInOrderAndOnce() {
    List<String> names = List.of("2026-12-13", "2026-12-12", "2026-12-13");

    assertEquals(
        List.of(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 13)),
        new ChangedDaysRequest(Map.of("days", names)).days());
  }

  @Test
  void aRequestWithoutDaysIsAMistake() {
    assertThrows(IllegalArgumentException.class, () -> new ChangedDaysRequest(Map.of()).days());
    assertThrows(
        IllegalArgumentException.class,
        () -> new ChangedDaysRequest(Map.of("days", List.of())).days());
  }
}
