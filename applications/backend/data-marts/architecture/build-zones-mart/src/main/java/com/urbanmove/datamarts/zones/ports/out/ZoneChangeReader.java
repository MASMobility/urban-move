package com.urbanmove.datamarts.zones.ports.out;

import com.urbanmove.datamarts.zones.domain.model.ZoneChange;
import java.time.LocalDate;
import java.util.List;

public interface ZoneChangeReader {

  List<ZoneChange> changesOn(List<LocalDate> days);
}
