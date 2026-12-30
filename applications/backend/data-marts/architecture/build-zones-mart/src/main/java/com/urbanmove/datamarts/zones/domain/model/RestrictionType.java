package com.urbanmove.datamarts.zones.domain.model;

import java.util.Locale;

public enum RestrictionType {
  NO_PARKING,
  PARKING_HOURS;

  public static RestrictionType ofLabel(String label) {
    return valueOf(label.toUpperCase(Locale.ROOT));
  }

  public String label() {
    return name().toLowerCase(Locale.ROOT);
  }
}
