package com.urbanmove.datamarts.fleet.application;

import static com.urbanmove.datamarts.fleet.SampleFleetEvent.event;
import static com.urbanmove.datamarts.fleet.SampleFleetEvent.purchase;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.urbanmove.datamarts.fleet.domain.model.FleetDay;
import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.ports.out.FleetDayStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class FleetMartBuilderTest {

  private static final LocalDate DAY_10 = LocalDate.of(2026, 12, 10);
  private static final LocalDate DAY_12 = LocalDate.of(2026, 12, 12);
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

  private final List<FleetEvent> lake = new ArrayList<>();
  private final InMemoryFleetDayStore store = new InMemoryFleetDayStore();
  private final FleetMartBuilder builder =
      new FleetMartBuilder(
          this::eventsBetween,
          store,
          Clock.fixed(Instant.parse("2026-12-13T18:00:00Z"), ZoneOffset.UTC));

  @Test
  void theFirstBuildStartsWithTheFirstEventOfTheLake() {
    lake.add(purchase("vehicle-1", "2026-12-10T08:00:00Z"));

    builder.build(List.of(TODAY));

    assertEquals(4, store.days.size());
    assertEquals("available", statusOn(DAY_10));
  }

  @Test
  void aLateEventChangesItsDayAndTheOnesAfterIt() {
    lake.add(purchase("vehicle-1", "2026-12-10T08:00:00Z"));
    builder.build(List.of(TODAY));

    lake.add(event("vehicle-1", "VehicleReserved", "2026-12-12T09:00:00Z"));
    builder.build(List.of(DAY_12));

    assertEquals("available", statusOn(DAY_12.minusDays(1)));
    assertEquals("reserved", statusOn(DAY_12));
    assertEquals("reserved", statusOn(TODAY));
  }

  @Test
  void aBuildWithNoVehiclesYetStoresNothing() {
    builder.build(List.of(TODAY));

    assertEquals(0, store.days.size());
  }

  private String statusOn(LocalDate day) {
    return store.days.get(day).vehicles().get("vehicle-1").status().label();
  }

  private List<FleetEvent> eventsBetween(LocalDate firstDay, LocalDate lastDay) {
    return lake.stream()
        .filter(event -> !event.day().isBefore(firstDay) && !event.day().isAfter(lastDay))
        .toList();
  }

  private static final class InMemoryFleetDayStore implements FleetDayStore {
    final TreeMap<LocalDate, FleetDay> days = new TreeMap<>();

    @Override
    public void prepare() {}

    @Override
    public Optional<FleetDay> lastBefore(LocalDate day) {
      return Optional.ofNullable(days.lowerEntry(day)).map(Map.Entry::getValue);
    }

    @Override
    public void replaceFrom(LocalDate firstDay, List<FleetDay> fleetDays) {
      days.tailMap(firstDay, true).clear();
      fleetDays.forEach(fleetDay -> days.put(fleetDay.day(), fleetDay));
    }
  }
}
