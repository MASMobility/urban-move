package com.urbanmove.datamarts.fleet.domain.model;

import java.util.Locale;

public enum VehicleStatus {
  AVAILABLE,
  RESERVED,
  IN_USE,
  LOW_BATTERY,
  WITHDRAWN,
  CHARGING,
  CHECK_UP,
  REPAIRING,
  RELOCATING,
  READY_FOR_SERVICE,
  RETIRED;

  public static VehicleStatus ofLabel(String label) {
    return valueOf(label.toUpperCase(Locale.ROOT));
  }

  public String label() {
    return name().toLowerCase(Locale.ROOT);
  }
}
