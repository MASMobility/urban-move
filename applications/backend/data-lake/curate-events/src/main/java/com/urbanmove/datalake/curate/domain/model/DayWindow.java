package com.urbanmove.datalake.curate.domain.model;

import java.time.LocalDate;
import java.util.List;

public record DayWindow(LocalDate from, LocalDate to) {

  private static final int MAX_DAYS = 31;

  public DayWindow {
    if (to.isBefore(from) || !to.isBefore(from.plusDays(MAX_DAYS))) {
      throw new IllegalArgumentException(
          "The window must have between 1 and %d days: %s to %s".formatted(MAX_DAYS, from, to));
    }
  }

  public static DayWindow endingOn(LocalDate lastDay, int days) {
    return new DayWindow(lastDay.minusDays(days - 1L), lastDay);
  }

  public List<LocalDate> days() {
    return from.datesUntil(to.plusDays(1)).toList();
  }
}
