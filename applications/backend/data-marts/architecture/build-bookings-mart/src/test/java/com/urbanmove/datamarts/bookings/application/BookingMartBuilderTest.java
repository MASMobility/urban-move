package com.urbanmove.datamarts.bookings.application;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.bookings.domain.model.BookingTotals;
import com.urbanmove.datamarts.bookings.domain.model.Reservation;
import com.urbanmove.datamarts.bookings.domain.model.ReservationMilestones;
import com.urbanmove.datamarts.bookings.domain.model.ReservationStatus;
import com.urbanmove.datamarts.bookings.domain.model.ZoneDay;
import com.urbanmove.datamarts.bookings.ports.out.BookingStore;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BookingMartBuilderTest {

  private static final LocalDate DAY_12 = LocalDate.of(2026, 12, 12);
  private static final LocalDate DAY_13 = LocalDate.of(2026, 12, 13);
  private static final Optional<Instant> NEVER = Optional.empty();

  private final List<Reservation> lake = new ArrayList<>();
  private final List<LocalDate> daysRead = new ArrayList<>();
  private final InMemoryBookingStore store = new InMemoryBookingStore();

  @Test
  void theDayBeforeIsBuiltTooBecauseAReservationMayEndAfterMidnight() {
    lake.add(reservation("late", "2026-12-12T23:55:00Z", at("2026-12-13T00:05:00Z"), NEVER));

    build(DAY_13);

    assertEquals(List.of(DAY_12, DAY_13, DAY_13.plusDays(1)), daysRead);
    assertEquals(
        List.of(totals(DAY_12, Map.of(ReservationStatus.CONVERTED, 1L))), store.totals);
  }

  @Test
  void aReservationMadeOnADayThatIsOnlyReadToFinishTheOthersIsNotStored() {
    lake.add(reservation("next-day", "2026-12-14T08:00:00Z", NEVER, NEVER));

    build(DAY_13);

    assertEquals(List.of(), store.reservations);
    assertEquals(List.of(), store.totals);
  }

  @Test
  void theReservationsOfAZoneAreCountedByHowTheyEnded() {
    lake.add(reservation("ridden", "2026-12-13T08:00:00Z", at("2026-12-13T08:05:00Z"), NEVER));
    lake.add(reservation("cancelled", "2026-12-13T09:00:00Z", NEVER, at("2026-12-13T09:01:00Z")));
    lake.add(reservation("open", "2026-12-13T10:00:00Z", NEVER, NEVER));

    build(DAY_13);

    BookingTotals counted = store.totals.getFirst();
    assertEquals(3, counted.made());
    assertEquals(1, counted.count(ReservationStatus.CONVERTED));
    assertEquals(1, counted.count(ReservationStatus.CANCELLED));
    assertEquals(1, counted.count(ReservationStatus.PENDING));
    assertEquals(0, counted.count(ReservationStatus.EXPIRED));
  }

  @Test
  void aConfirmedReservationIsActiveUntilItEnds() {
    Optional<Instant> confirmed = at("2026-12-13T08:01:00Z");
    Optional<Instant> expired = at("2026-12-13T08:15:00Z");

    assertEquals(
        ReservationStatus.ACTIVE,
        new ReservationMilestones(confirmed, NEVER, NEVER, NEVER).status());
    assertEquals(
        ReservationStatus.EXPIRED,
        new ReservationMilestones(confirmed, NEVER, NEVER, expired).status());
  }

  private void build(LocalDate... changedDays) {
    new BookingMartBuilder(this::read, store).build(List.of(changedDays));
  }

  private List<Reservation> read(List<LocalDate> days) {
    daysRead.addAll(days);
    return lake;
  }

  private static BookingTotals totals(LocalDate day, Map<ReservationStatus, Long> byStatus) {
    return new BookingTotals(new ZoneDay(day, "zone-a"), byStatus);
  }

  private static Reservation reservation(
      String id, String reservedAt, Optional<Instant> riddenAt, Optional<Instant> cancelledAt) {
    Instant start = Instant.parse(reservedAt);
    return new Reservation(
        id,
        "user-1",
        "vehicle-1",
        "zone-a",
        start,
        start.plusSeconds(900),
        new ReservationMilestones(NEVER, riddenAt, cancelledAt, NEVER),
        Optional.empty());
  }

  private static Optional<Instant> at(String instant) {
    return Optional.of(Instant.parse(instant));
  }

  private static final class InMemoryBookingStore implements BookingStore {
    final List<Reservation> reservations = new ArrayList<>();
    final List<BookingTotals> totals = new ArrayList<>();

    @Override
    public void replaceReservations(List<Reservation> made) {
      reservations.addAll(made);
    }

    @Override
    public void replaceTotals(List<BookingTotals> counted) {
      totals.addAll(counted);
    }
  }
}
