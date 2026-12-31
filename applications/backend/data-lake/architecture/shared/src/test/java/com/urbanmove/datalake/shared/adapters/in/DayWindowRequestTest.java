package com.urbanmove.datalake.shared.adapters.in;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urbanmove.datalake.shared.domain.model.DayWindow;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DayWindowRequestTest {

  @Test
  void aScheduledRunAsksForNoWindow() {
    assertEquals(
        Optional.empty(),
        windowIn(
            Map.of(
                "detail-type",
                "Scheduled Event",
                "detail",
                Map.of(),
                "time",
                "2026-12-13T10:00:00Z")));
  }

  @Test
  void halfAWindowIsAMistakeAndNotAScheduledRun() {
    assertThrows(
        IllegalArgumentException.class, () -> windowIn(Map.of("from", "2026-12-01")));
    assertThrows(
        IllegalArgumentException.class, () -> windowIn(Map.of("from", "2026-12-01", "to", 7)));
  }

  @Test
  void theWindowIsReadFromTheRequest() {
    DayWindow expected = new DayWindow(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1));

    assertEquals(
        Optional.of(expected), windowIn(Map.of("from", "2026-12-31", "to", "2027-01-01")));
  }

  private static Optional<DayWindow> windowIn(Map<String, Object> event) {
    return new DayWindowRequest(event).window();
  }
}
