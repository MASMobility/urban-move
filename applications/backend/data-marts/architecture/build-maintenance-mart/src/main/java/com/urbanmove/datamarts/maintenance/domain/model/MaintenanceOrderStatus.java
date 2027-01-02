package com.urbanmove.datamarts.maintenance.domain.model;

import java.util.Locale;

public enum MaintenanceOrderStatus {
  OPEN,
  IN_PROGRESS,
  READY,
  CANCELLED,
  COMPLETED;

  public static MaintenanceOrderStatus ofLabel(String label) {
    return valueOf(label.toUpperCase(Locale.ROOT));
  }

  public String label() {
    return name().toLowerCase(Locale.ROOT);
  }
}
