package com.urbanmove.datamarts.rides.ports.out;

import com.urbanmove.datamarts.rides.domain.model.FinishedRide;
import java.util.List;

public interface RideGraph {

  void connect(List<FinishedRide> rides);
}
