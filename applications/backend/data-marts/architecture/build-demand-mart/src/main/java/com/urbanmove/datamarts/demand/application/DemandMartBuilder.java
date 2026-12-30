package com.urbanmove.datamarts.demand.application;

import com.urbanmove.datamarts.demand.domain.rules.DemandGrouper;
import com.urbanmove.datamarts.demand.ports.out.DemandReader;
import com.urbanmove.datamarts.demand.ports.out.DemandStore;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import java.time.LocalDate;
import java.util.List;

public record DemandMartBuilder(DemandReader reader, DemandStore store) implements MartBuilder {

  @Override
  public void build(List<LocalDate> changedDays) {
    store.replace(DemandGrouper.byZoneHour(reader.countsOn(changedDays)));
  }
}
