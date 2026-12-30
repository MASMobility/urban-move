package com.urbanmove.datamarts.demand.ports.out;

import com.urbanmove.datamarts.demand.domain.model.HourlyDemand;
import java.util.List;

public interface DemandStore {

  void replace(List<HourlyDemand> demand);
}
