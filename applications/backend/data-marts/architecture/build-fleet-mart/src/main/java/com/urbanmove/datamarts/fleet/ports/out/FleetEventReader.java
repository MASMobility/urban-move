package com.urbanmove.datamarts.fleet.ports.out;

import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import java.time.LocalDate;
import java.util.List;

public interface FleetEventReader {

  List<FleetEvent> inOrderBetween(LocalDate firstDay, LocalDate lastDay);
}
