package com.urbanmove.datalake.shared.domain.model;

import java.time.LocalDate;
import java.util.Locale;

public enum CuratedDataset {
  EVENTS,
  TELEMETRY;

  private static final String READING = "TelemetryReported";

  public static CuratedDataset of(String eventType) {
    return eventType.equals(READING) ? TELEMETRY : EVENTS;
  }

  public boolean includes(EventFile file) {
    return of(file.eventType()) == this;
  }

  public String folder() {
    return name().toLowerCase(Locale.ROOT);
  }

  public String dayPrefix(LocalDate day) {
    return "curated/%s/day=%s/".formatted(folder(), day);
  }
}
