package com.urbanmove.datamarts.fleet.ports.out;

import com.urbanmove.datamarts.fleet.domain.model.FleetDay;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FleetDayStore {

  void prepare();

  Optional<FleetDay> lastBefore(LocalDate day);

  void replaceFrom(LocalDate firstDay, List<FleetDay> fleetDays);
}
