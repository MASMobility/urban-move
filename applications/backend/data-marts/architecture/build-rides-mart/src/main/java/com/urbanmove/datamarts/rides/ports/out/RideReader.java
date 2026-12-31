package com.urbanmove.datamarts.rides.ports.out;

import com.urbanmove.datamarts.rides.domain.model.FinishedRide;
import java.time.LocalDate;
import java.util.List;

public interface RideReader {

  List<FinishedRide> finishedOn(List<LocalDate> days);
}
