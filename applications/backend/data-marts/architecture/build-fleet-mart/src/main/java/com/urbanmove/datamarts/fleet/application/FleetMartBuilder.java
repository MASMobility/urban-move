package com.urbanmove.datamarts.fleet.application;

import com.urbanmove.datamarts.fleet.domain.model.FleetDay;
import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.rules.FleetReplay;
import com.urbanmove.datamarts.fleet.ports.out.FleetDayStore;
import com.urbanmove.datamarts.fleet.ports.out.FleetEventReader;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

public record FleetMartBuilder(FleetEventReader reader, FleetDayStore store, Clock clock)
    implements MartBuilder {

  @Override
  public void build(List<LocalDate> changedDays) {
    store.prepare();
    store
        .lastBefore(Collections.min(changedDays))
        .ifPresentOrElse(this::continueFrom, this::startFromTheFirstEvent);
  }

  private void continueFrom(FleetDay start) {
    replay(start, reader.inOrderBetween(start.nextDay(), today()));
  }

  private void startFromTheFirstEvent() {
    List<FleetEvent> events = reader.inOrderBetween(LocalDate.EPOCH, today());
    events.stream()
        .findFirst()
        .map(first -> FleetDay.emptyOn(first.day().minusDays(1)))
        .ifPresent(start -> replay(start, events));
  }

  private void replay(FleetDay start, List<FleetEvent> events) {
    store.replaceFrom(start.nextDay(), FleetReplay.replay(start, events, today()));
  }

  private LocalDate today() {
    return LocalDate.now(clock);
  }
}
