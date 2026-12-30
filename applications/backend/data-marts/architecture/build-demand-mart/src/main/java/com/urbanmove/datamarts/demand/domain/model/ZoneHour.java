package com.urbanmove.datamarts.demand.domain.model;

public record ZoneHour(String zoneId, String hour) {

  private static final int DAY_LENGTH = "2026-12-13".length();

  public String day() {
    return hour.substring(0, DAY_LENGTH);
  }
}
