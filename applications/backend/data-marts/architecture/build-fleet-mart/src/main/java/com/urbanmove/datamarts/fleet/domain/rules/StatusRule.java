package com.urbanmove.datamarts.fleet.domain.rules;

import com.urbanmove.datamarts.fleet.domain.model.FleetEvent;
import com.urbanmove.datamarts.fleet.domain.model.VehicleStatus;
import java.util.Set;

public record StatusRule(EventPattern cause, Set<VehicleStatus> from, VehicleStatus to) {

  public boolean isCausedBy(FleetEvent event) {
    return cause.matches(event);
  }

  public boolean appliesTo(VehicleStatus status) {
    return from.contains(status);
  }
}
