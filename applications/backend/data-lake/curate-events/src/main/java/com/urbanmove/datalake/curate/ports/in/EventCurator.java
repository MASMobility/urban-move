package com.urbanmove.datalake.curate.ports.in;

import com.urbanmove.datalake.curate.domain.model.DayWindow;
import java.time.LocalDate;
import java.util.List;

public interface EventCurator {

  List<LocalDate> refreshRecentDays();

  List<LocalDate> rebuild(DayWindow window);
}
