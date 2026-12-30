package com.urbanmove.datamarts.bookings.adapters.out;

import com.urbanmove.datamarts.bookings.domain.model.Reservation;
import com.urbanmove.datamarts.bookings.domain.model.ReservationMilestones;
import com.urbanmove.datamarts.bookings.ports.out.ReservationReader;
import com.urbanmove.datamarts.shared.adapters.out.AthenaLakeReader;
import com.urbanmove.datamarts.shared.adapters.out.LakeQuery;
import com.urbanmove.datamarts.shared.adapters.out.LakeRow;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AthenaReservationReader(AthenaLakeReader lake) implements ReservationReader {

  private static final LakeQuery RESERVATIONS = LakeQuery.fromResource("/reservations.sql");

  @Override
  public List<Reservation> madeAccordingTo(List<LocalDate> daysOfEvents) {
    return lake.read(RESERVATIONS.onDays(daysOfEvents), AthenaReservationReader::toReservation);
  }

  private static Reservation toReservation(LakeRow row) {
    return new Reservation(
        row.text("reservation_id"),
        row.text("user_id"),
        row.text("vehicle_id"),
        row.text("zone_id"),
        row.instant("reserved_at"),
        Instant.parse(row.text("expires_at")),
        milestonesOf(row),
        row.optionalText("cancel_reason"));
  }

  private static ReservationMilestones milestonesOf(LakeRow row) {
    return new ReservationMilestones(
        row.optionalInstant("confirmed_at"),
        row.optionalInstant("ride_started_at"),
        row.optionalInstant("cancelled_at"),
        row.optionalInstant("expired_at"));
  }
}
