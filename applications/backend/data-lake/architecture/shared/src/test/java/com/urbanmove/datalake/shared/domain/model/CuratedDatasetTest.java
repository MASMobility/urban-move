package com.urbanmove.datalake.shared.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CuratedDatasetTest {

  private static final LocalDate DAY = LocalDate.of(2026, 12, 31);

  @Test
  void readingsAreCuratedApartFromTheOtherEvents() {
    EventFile readings = trusted("TelemetryReported");
    EventFile rides = trusted("RideFinished");

    assertTrue(CuratedDataset.TELEMETRY.includes(readings));
    assertFalse(CuratedDataset.TELEMETRY.includes(rides));
    assertTrue(CuratedDataset.EVENTS.includes(rides));
    assertFalse(CuratedDataset.EVENTS.includes(readings));
  }

  @Test
  void eachDatasetHasItsFolder() {
    assertEquals("curated/events/day=2026-12-31/", CuratedDataset.EVENTS.dayPrefix(DAY));
    assertEquals("curated/telemetry/day=2026-12-31/", CuratedDataset.TELEMETRY.dayPrefix(DAY));
  }

  private static EventFile trusted(String eventType) {
    return new EventFile(LakeZone.TRUSTED, DAY, eventType, 3, "ab-1");
  }
}
