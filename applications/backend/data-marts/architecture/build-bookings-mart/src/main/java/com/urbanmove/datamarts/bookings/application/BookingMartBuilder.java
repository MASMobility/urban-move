package com.urbanmove.datamarts.bookings.application;

import com.urbanmove.datamarts.bookings.domain.model.Reservation;
import com.urbanmove.datamarts.bookings.domain.rules.BookingCounter;
import com.urbanmove.datamarts.bookings.domain.rules.BookingDays;
import com.urbanmove.datamarts.bookings.ports.out.BookingStore;
import com.urbanmove.datamarts.bookings.ports.out.ReservationReader;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import java.time.LocalDate;
import java.util.List;

public record BookingMartBuilder(ReservationReader reader, BookingStore store)
    implements MartBuilder {

  @Override
  public void build(List<LocalDate> changedDays) {
    List<Reservation> reservations =
        madeOn(BookingDays.withReservationsThatMayHaveChanged(changedDays));
    store.replaceReservations(reservations);
    store.replaceTotals(BookingCounter.totalsOf(reservations));
  }

  private List<Reservation> madeOn(List<LocalDate> days) {
    return reader.madeAccordingTo(BookingDays.withEventsOfReservationsMadeOn(days)).stream()
        .filter(reservation -> days.contains(reservation.day()))
        .toList();
  }
}
