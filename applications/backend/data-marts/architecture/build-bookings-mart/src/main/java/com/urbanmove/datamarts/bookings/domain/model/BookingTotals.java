package com.urbanmove.datamarts.bookings.domain.model;

import java.util.Map;

public record BookingTotals(ZoneDay zoneDay, Map<ReservationStatus, Long> byStatus) {

  public long made() {
    return byStatus.values().stream().mapToLong(Long::longValue).sum();
  }

  public long count(ReservationStatus status) {
    return byStatus.getOrDefault(status, 0L);
  }
}
