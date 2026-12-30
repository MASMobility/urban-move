package com.urbanmove.datamarts.demand.ports.out;

import com.urbanmove.datamarts.demand.domain.model.DemandCount;
import java.time.LocalDate;
import java.util.List;

public interface DemandReader {

  List<DemandCount> countsOn(List<LocalDate> days);
}
