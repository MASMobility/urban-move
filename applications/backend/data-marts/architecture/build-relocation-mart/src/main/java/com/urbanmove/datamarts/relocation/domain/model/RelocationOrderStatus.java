package com.urbanmove.datamarts.relocation.domain.model;

import java.util.Locale;

public enum RelocationOrderStatus {
  PENDING,
  ASSIGNED,
  IN_PROGRESS,
  CANCELLED,
  COMPLETED;

  public static RelocationOrderStatus ofLabel(String label) {
    return valueOf(label.toUpperCase(Locale.ROOT));
  }

  public String label() {
    return name().toLowerCase(Locale.ROOT);
  }
}
