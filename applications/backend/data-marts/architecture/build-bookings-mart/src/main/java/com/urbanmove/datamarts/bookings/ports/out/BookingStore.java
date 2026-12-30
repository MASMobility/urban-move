package com.urbanmove.datamarts.bookings.ports.out;

import com.urbanmove.datamarts.bookings.domain.model.BookingTotals;
import com.urbanmove.datamarts.bookings.domain.model.Reservation;
import java.util.List;

public interface BookingStore {

  void replaceReservations(List<Reservation> reservations);

  void replaceTotals(List<BookingTotals> totals);
}
