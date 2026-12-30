package com.urbanmove.datamarts.bookings.domain.model;

import java.util.Locale;

public enum ReservationStatus {
  PENDING,
  ACTIVE,
  CONVERTED,
  CANCELLED,
  EXPIRED;

  public String label() {
    return name().toLowerCase(Locale.ROOT);
  }
}
