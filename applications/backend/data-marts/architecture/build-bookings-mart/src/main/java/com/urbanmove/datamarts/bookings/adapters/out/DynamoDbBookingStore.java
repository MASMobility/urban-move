package com.urbanmove.datamarts.bookings.adapters.out;

import com.urbanmove.datamarts.bookings.domain.model.BookingTotals;
import com.urbanmove.datamarts.bookings.domain.model.Reservation;
import com.urbanmove.datamarts.bookings.domain.model.ReservationMilestones;
import com.urbanmove.datamarts.bookings.domain.model.ReservationStatus;
import com.urbanmove.datamarts.bookings.domain.rules.ReservationRules;
import com.urbanmove.datamarts.bookings.ports.out.BookingStore;
import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItem;
import com.urbanmove.datamarts.shared.adapters.out.DynamoDbItemWriter;
import java.util.List;
import java.util.stream.Stream;

public record DynamoDbBookingStore(DynamoDbItemWriter reservations, DynamoDbItemWriter totals)
    implements BookingStore {

  @Override
  public void replaceReservations(List<Reservation> made) {
    reservations.replace(made.stream().map(DynamoDbBookingStore::toItem).toList());
  }

  @Override
  public void replaceTotals(List<BookingTotals> counted) {
    totals.replace(counted.stream().map(DynamoDbBookingStore::toItem).toList());
  }

  private static DynamoDbItem toItem(Reservation reservation) {
    ReservationMilestones milestones = reservation.milestones();
    return new DynamoDbItem()
        .text("reservationId", reservation.reservationId())
        .text("userId", reservation.userId())
        .text("vehicleId", reservation.vehicleId())
        .text("zoneId", reservation.zoneId())
        .text("status", ReservationRules.status(milestones).label())
        .text("reservedAt", reservation.reservedAt())
        .text("expiresAt", reservation.expiresAt())
        .optionalText("confirmedAt", milestones.confirmedAt())
        .optionalText("endedAt", ReservationRules.endedAt(milestones))
        .optionalText("cancelReason", reservation.cancelReason());
  }

  private static DynamoDbItem toItem(BookingTotals totals) {
    DynamoDbItem item =
        new DynamoDbItem()
            .text("day", totals.zoneDay().day())
            .text("zoneId", totals.zoneDay().zoneId())
            .number("made", totals.made());
    Stream.of(ReservationStatus.values())
        .forEach(status -> item.number(status.label(), totals.count(status)));
    return item;
  }
}
