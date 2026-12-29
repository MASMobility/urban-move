package com.urbanmove.datalake.shared.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EventFileTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 13);

  @Test
  void keyIsPartitionedByDayAndTypeAndCarriesTheNumberOfEvents() {
    EventFile file = new EventFile(LakeZone.RAW, DAY, "RideFinished", 12, "ab-1");

    assertEquals("raw/events/day=2026-12-13/event_type=RideFinished/12-ab-1.json", file.key());
    assertEquals(file, EventFile.parse(file.key()));
  }

  @Test
  void sameEventsGetTheSameIdInAnyOrder() {
    assertEquals(EventFile.idOf(List.of("a", "b")), EventFile.idOf(List.of("b", "a")));
    assertNotEquals(EventFile.idOf(List.of("a", "b")), EventFile.idOf(List.of("a", "c")));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "../curated", "Ride/Finished", "Ride Finished"})
  void anEventTypeCannotChangeTheFolder(String type) {
    assertThrows(
        IllegalArgumentException.class, () -> new EventFile(LakeZone.RAW, DAY, type, 1, "ab"));
  }

  @Test
  void rejectsKeysThatAreNotEventFiles() {
    assertThrows(
        IllegalArgumentException.class, () -> EventFile.parse("raw/telemetry/2026/file.gz"));
  }
}
