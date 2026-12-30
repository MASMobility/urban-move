package com.urbanmove.datamarts.zones.application;

import static java.util.Comparator.comparingInt;

import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import com.urbanmove.datamarts.zones.domain.model.ZoneChange;
import com.urbanmove.datamarts.zones.ports.out.ZoneChangeReader;
import com.urbanmove.datamarts.zones.ports.out.ZoneStore;
import java.time.LocalDate;
import java.util.List;

public record ZoneMartBuilder(ZoneChangeReader reader, ZoneStore store) implements MartBuilder {

  @Override
  public void build(List<LocalDate> changedDays) {
    reader.changesOn(changedDays).stream()
        .sorted(comparingInt(ZoneChange::version))
        .forEachOrdered(store::applyUnlessOlder);
  }
}
