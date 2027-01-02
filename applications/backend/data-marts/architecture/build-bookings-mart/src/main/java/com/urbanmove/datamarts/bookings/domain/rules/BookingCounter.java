package com.urbanmove.datamarts.bookings.domain.rules;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;

import com.urbanmove.datamarts.bookings.domain.model.BookingTotals;
import com.urbanmove.datamarts.bookings.domain.model.Reservation;
import com.urbanmove.datamarts.bookings.domain.model.ReservationStatus;
import com.urbanmove.datamarts.bookings.domain.model.ZoneDay;
import java.util.List;
import java.util.Map;

public final class BookingCounter {

  private BookingCounter() {}

  public static List<BookingTotals> totalsOf(List<Reservation> reservations) {
    return countByZoneDay(reservations).entrySet().stream()
        .map(counted -> new BookingTotals(counted.getKey(), counted.getValue()))
        .toList();
  }

  private static Map<ZoneDay, Map<ReservationStatus, Long>> countByZoneDay(
      List<Reservation> reservations) {
    return reservations.stream()
        .collect(
            groupingBy(
                reservation -> new ZoneDay(reservation.day(), reservation.zoneId()),
                groupingBy(BookingCounter::statusOf, counting())));
  }

  private static ReservationStatus statusOf(Reservation reservation) {
    return ReservationRules.status(reservation.milestones());
  }
}
