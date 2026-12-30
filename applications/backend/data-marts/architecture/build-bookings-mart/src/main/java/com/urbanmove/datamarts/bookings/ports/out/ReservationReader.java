package com.urbanmove.datamarts.bookings.ports.out;

import com.urbanmove.datamarts.bookings.domain.model.Reservation;
import java.time.LocalDate;
import java.util.List;

public interface ReservationReader {

  List<Reservation> madeAccordingTo(List<LocalDate> daysOfEvents);
}
