package com.urbanmove.datamarts.bookings.domain.rules;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

public final class BookingDays {

  private BookingDays() {}

  public static List<LocalDate> withReservationsThatMayHaveChanged(List<LocalDate> changedDays) {
    return union(changedDays, changedDays.stream().map(day -> day.minusDays(1)));
  }

  public static List<LocalDate> withEventsOfReservationsMadeOn(List<LocalDate> days) {
    return union(days, days.stream().map(day -> day.plusDays(1)));
  }

  private static List<LocalDate> union(List<LocalDate> days, Stream<LocalDate> others) {
    return Stream.concat(days.stream(), others).distinct().sorted().toList();
  }
}
