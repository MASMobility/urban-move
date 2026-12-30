package com.urbanmove.datamarts.zones.domain.model;

import java.util.Locale;

public enum ZoneChangeType {
  CREATED(true),
  UPDATED(true),
  DELETED(false);

  private final boolean keepsTheZone;

  ZoneChangeType(boolean keepsTheZone) {
    this.keepsTheZone = keepsTheZone;
  }

  public static ZoneChangeType ofLabel(String label) {
    return valueOf(label.toUpperCase(Locale.ROOT));
  }

  public boolean keepsTheZone() {
    return keepsTheZone;
  }
}
