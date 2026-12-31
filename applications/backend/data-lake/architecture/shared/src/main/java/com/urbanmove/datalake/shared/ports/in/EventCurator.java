package com.urbanmove.datalake.shared.ports.in;

import com.urbanmove.datalake.shared.domain.model.DayWindow;
import java.time.LocalDate;
import java.util.List;

public interface EventCurator {

  List<LocalDate> refreshRecentDays();

  List<LocalDate> rebuild(DayWindow window);
}
