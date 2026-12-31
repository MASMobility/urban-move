package com.urbanmove.datamarts.rides.application;

import com.urbanmove.datamarts.rides.ports.out.RideGraph;
import com.urbanmove.datamarts.rides.ports.out.RideReader;
import com.urbanmove.datamarts.shared.ports.in.MartBuilder;
import java.time.LocalDate;
import java.util.List;

public record RideMartBuilder(RideReader reader, RideGraph graph) implements MartBuilder {

  @Override
  public void build(List<LocalDate> changedDays) {
    graph.connect(reader.finishedOn(changedDays));
  }
}
